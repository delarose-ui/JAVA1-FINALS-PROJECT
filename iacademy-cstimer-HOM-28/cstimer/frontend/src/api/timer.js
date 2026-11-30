// Every timer-related backend call (HOM-21 to HOM-46). Shapes are documented in docs/API_REFERENCE.md.
import { request } from './client.js'

// ---- scrambles ----
/** { scramble, facelets, mode } */
// random-state like csTimer (HOM-44); the server answers with random-move while its solver is still starting.
export const fetchScramble = (signal) => request('/api/scrambles/3x3?mode=random-state', { signal })

// ---- sessions ----
/** [{ id, name, solveCount }], oldest first */
export const fetchSessions = () => request('/api/sessions')
export const createSession = (name) => request('/api/sessions', { method: 'POST', body: { name } })
export const renameSession = (id, name) => request(`/api/sessions/${id}`, { method: 'PUT', body: { name } })
export const deleteSession = (id) => request(`/api/sessions/${id}`, { method: 'DELETE' })
export const resetSession = (id) => request(`/api/sessions/${id}/solves`, { method: 'DELETE' })

// ---- solves ----
export const SOLVE_PAGE = 500
/** Newest first. before = id of the last solve already loaded. */
export const fetchSolves = (sessionId, { limit = SOLVE_PAGE, before } = {}) =>
  request(`/api/sessions/${sessionId}/solves?limit=${limit}${before ? `&before=${before}` : ''}`)
/** body: { timeMs, scramble, penalty, solvedAt, comment } */
export const saveSolve = (sessionId, body) => request(`/api/sessions/${sessionId}/solves`, { method: 'POST', body })
/** changes: { penalty } and/or { comment } */
export const updateSolve = (id, changes) => request(`/api/solves/${id}`, { method: 'PATCH', body: changes })
export const deleteSolve = (id) => request(`/api/solves/${id}`, { method: 'DELETE' })

// ---- statistics ----
/** { count, dnfCount, single: { current, best, worst }, mo3: { current, best }, ao100, sessionMean, sessionAverage } */
export const fetchStats = (sessionId) => request(`/api/sessions/${sessionId}/stats`)
/** { solveIds, times, mo3, ao100 }: one entry per solve, oldest first */
export const fetchTrend = (sessionId) => request(`/api/sessions/${sessionId}/stats/trend`)

// ---- settings ----
/** { inspectionEnabled, hideTimeWhileRunning, timePrecision, activeSessionId } */
export const fetchSettings = () => request('/api/settings')
export const saveSettings = (settings) => request('/api/settings', { method: 'PUT', body: settings })

// ---- export and import ----
/** Downloads the session as a file. Uses fetch + blob because the request needs the bearer token. */
export async function downloadExport(sessionId, format) {
  const response = await request(`/api/sessions/${sessionId}/export?format=${format}`, { raw: true })
  const blob = await response.blob()
  const disposition = response.headers.get('content-disposition') || ''
  const fileName = fileNameFrom(disposition) || `cstimer-session.${format}`
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
  return fileName
}

/** The file name from a Content-Disposition header; prefers the RFC 5987 filename* form. */
export function fileNameFrom(disposition) {
  const extended = /filename\*\s*=\s*(?:UTF-8|utf-8)''([^;]+)/.exec(disposition || '')
  if (extended) return decodeURIComponent(extended[1].trim())
  const plain = /filename\s*=\s*"?([^";]+)"?/.exec(disposition || '')
  return plain ? plain[1].trim() : null
}

/** { imported, skipped, errors: ["Row 3: ..."] } */
export function importFile(sessionId, file) {
  const form = new FormData()
  form.append('file', file)
  return request(`/api/sessions/${sessionId}/import`, { method: 'POST', body: form })
}
