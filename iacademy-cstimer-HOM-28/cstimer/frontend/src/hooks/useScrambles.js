import { useCallback, useEffect, useRef, useState } from 'react'
import { fetchScramble } from '../api/timer.js'

export const SCRAMBLE_HISTORY = 20

/**
 * The scramble shown above the timer, with previous/next (HOM-21). Keeps the last 20 scrambles in memory.
 * "Next" past the newest one fetches a new scramble. A solve copies its scramble text when it finishes, so moving
 * through the history can never change the scramble of a solve that was already saved.
 * Returns { current, loading, error, canPrev, prev, next, retry, consume }.
 */
export function useScrambles() {
  const [history, setHistory] = useState([])
  const [index, setIndex] = useState(-1)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const inFlight = useRef(null)

  const fetchNew = useCallback(async () => {
    if (inFlight.current) return inFlight.current
    setLoading(true)
    setError(null)
    const promise = fetchScramble()
      .then((scramble) => {
        setHistory((current) => {
          const next = [...current, scramble].slice(-SCRAMBLE_HISTORY)
          setIndex(next.length - 1)
          return next
        })
        return scramble
      })
      .catch((e) => {
        setError(e.message)
        return null
      })
      .finally(() => {
        setLoading(false)
        inFlight.current = null
      })
    inFlight.current = promise
    return promise
  }, [])

  useEffect(() => { fetchNew() }, [fetchNew])

  const next = useCallback(() => {
    if (index < history.length - 1) setIndex(index + 1)
    else fetchNew()
  }, [fetchNew, history.length, index])

  const prev = useCallback(() => {
    if (index > 0) setIndex(index - 1)
  }, [index])

  /** Call after a solve used the current scramble: always moves on to a brand-new one. */
  const consume = useCallback(() => fetchNew(), [fetchNew])

  return {
    current: index >= 0 ? history[index] : null,
    loading,
    error,
    canPrev: index > 0,
    prev,
    next,
    retry: fetchNew,
    consume,
  }
}
