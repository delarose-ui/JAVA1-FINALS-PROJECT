import { useEffect } from 'react'
import { setUnauthorizedHandler } from '../api/client.js'

/** Registers a function that runs when the API answers 401 to an authenticated request. Used by the route guard (HOM-17). */
export function useUnauthorizedHandler(handler) {
  useEffect(() => {
    setUnauthorizedHandler(handler)
    return () => setUnauthorizedHandler(null)
  }, [handler])
}
