// Retry queue for solve saves (HOM-46). Every finished solve is put in this queue first and sent from there, so a
// solve is never lost when the backend is down: the queue lives in localStorage and survives a page reload.
// This file holds the pure rules; hooks/useSolveQueue.js runs them.

export const QUEUE_KEY_PREFIX = 'cstimer.pendingSolves.'
export const MAX_BACKOFF_MS = 60_000

/** Wait before the next automatic attempt: 2 s, 4 s, 8 s ... capped at 60 s. */
export function backoffMs(attempts) {
  return Math.min(MAX_BACKOFF_MS, 2000 * 2 ** Math.max(0, attempts - 1))
}

/**
 * What to do after a failed save:
 *   'retry'  network error (status 0) or a server error (5xx): keep the solve and try again later
 *   'auth'   401: the user is being logged out; keep the solve for when they log in again
 *   'reject' any other 4xx (validation, session deleted): retrying cannot help, the user decides
 */
export function classifyError(error) {
  const status = error && typeof error.status === 'number' ? error.status : 0
  if (status === 0 || status >= 500) return 'retry'
  if (status === 401) return 'auth'
  return 'reject'
}

/**
 * True when a solve returned by the server is the queued one. After a network error the request may have reached
 * the server even though the answer was lost, so before sending again the queue looks for it among the newest
 * solves instead of saving it twice.
 */
export function isSameSolve(saved, body) {
  return saved.timeMs === body.timeMs && saved.scramble === body.scramble.trim()
    && Date.parse(saved.solvedAt) === Date.parse(body.solvedAt)
}

export function loadQueue(key, storage = globalThis.localStorage) {
  try {
    const items = JSON.parse(storage.getItem(key) || '[]')
    return Array.isArray(items) ? items : []
  } catch {
    return []
  }
}

export function saveQueue(key, items, storage = globalThis.localStorage) {
  try {
    if (items.length === 0) storage.removeItem(key)
    else storage.setItem(key, JSON.stringify(items))
  } catch {
    // Storage full or blocked: the queue still works for this page view.
  }
}

let counter = 0
export function newQueueItem(sessionId, body, now = Date.now()) {
  counter += 1
  return {
    clientId: `${now.toString(36)}-${counter}-${Math.random().toString(36).slice(2, 8)}`,
    sessionId,
    body,
    status: 'pending', // or 'rejected'
    attempts: 0,
    nextAttemptAt: 0,
    error: null,
  }
}
