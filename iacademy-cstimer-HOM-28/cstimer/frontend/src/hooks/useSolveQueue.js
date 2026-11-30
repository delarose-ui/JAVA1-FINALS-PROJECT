import { useCallback, useEffect, useRef, useState } from 'react'
import { fetchSolves, saveSolve } from '../api/timer.js'
import {
  QUEUE_KEY_PREFIX, backoffMs, classifyError, isSameSolve, loadQueue, newQueueItem, saveQueue,
} from '../timer/solveQueue.js'

/**
 * Sends finished solves to the backend in order, retrying network and server errors with backoff (HOM-46).
 * The queue is stored per user in localStorage. onSaved(item, savedSolve) runs for every solve that reached the
 * server. Returns { items, enqueue, retryNow, discard }.
 */
export function useSolveQueue({ userId, onSaved }) {
  const key = `${QUEUE_KEY_PREFIX}${userId ?? 'anonymous'}`
  const [items, setItemsState] = useState(() => loadQueue(key))
  const itemsRef = useRef(items)
  const busy = useRef(false)
  const timer = useRef(null)
  const savedRef = useRef(onSaved)
  savedRef.current = onSaved

  const setItems = useCallback((next) => {
    itemsRef.current = next
    saveQueue(key, next)
    setItemsState(next)
  }, [key])

  useEffect(() => {
    const loaded = loadQueue(key)
    itemsRef.current = loaded
    setItemsState(loaded)
  }, [key])

  const flush = useCallback(async () => {
    if (busy.current) return
    busy.current = true
    clearTimeout(timer.current)
    try {
      for (;;) {
        const item = itemsRef.current.find((i) => i.status === 'pending')
        if (!item) break
        const wait = item.nextAttemptAt - Date.now()
        if (wait > 0) {
          timer.current = setTimeout(flush, wait)
          break
        }
        let saved = null
        try {
          if (item.attempts > 0) {
            // The last attempt may have reached the server: never save the same solve twice.
            const newest = await fetchSolves(item.sessionId, { limit: 50 })
            saved = newest.find((s) => isSameSolve(s, item.body)) || null
          }
          if (!saved) saved = await saveSolve(item.sessionId, item.body)
          setItems(itemsRef.current.filter((i) => i.clientId !== item.clientId))
          savedRef.current && savedRef.current(item, saved)
        } catch (error) {
          const kind = classifyError(error)
          if (kind === 'reject') {
            setItems(itemsRef.current.map((i) => (i.clientId === item.clientId
              ? { ...i, status: 'rejected', error: error.message } : i)))
            continue
          }
          const attempts = item.attempts + 1
          const delay = backoffMs(attempts)
          setItems(itemsRef.current.map((i) => (i.clientId === item.clientId
            ? { ...i, attempts, nextAttemptAt: Date.now() + delay, error: error.message } : i)))
          if (kind === 'retry') timer.current = setTimeout(flush, delay)
          break // keep the order: nothing after this solve is sent before it
        }
      }
    } finally {
      busy.current = false
    }
  }, [setItems])

  // Send whatever is left from an earlier visit, and retry when the browser comes back online.
  useEffect(() => {
    flush()
    const online = () => {
      setItems(itemsRef.current.map((i) => ({ ...i, nextAttemptAt: 0 })))
      flush()
    }
    window.addEventListener('online', online)
    return () => {
      window.removeEventListener('online', online)
      clearTimeout(timer.current)
    }
  }, [flush, setItems])

  const enqueue = useCallback((sessionId, body) => {
    const item = newQueueItem(sessionId, body)
    setItems([...itemsRef.current, item])
    flush()
    return item
  }, [flush, setItems])

  const retryNow = useCallback(() => {
    setItems(itemsRef.current.map((i) => (i.status === 'pending' ? { ...i, nextAttemptAt: 0 } : i)))
    flush()
  }, [flush, setItems])

  const discard = useCallback((clientId) => {
    setItems(itemsRef.current.filter((i) => i.clientId !== clientId))
  }, [setItems])

  return { items, enqueue, retryNow, discard }
}
