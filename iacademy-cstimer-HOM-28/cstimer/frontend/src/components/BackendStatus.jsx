import { useEffect, useState } from 'react'
import { BASE_URL } from '../api/client.js'
import { pingBackend } from '../api/health.js'

// Shows whether the browser can reach the backend (and that CORS lets it). Placeholder until real pages exist.
export default function BackendStatus() {
  const [state, setState] = useState({ loading: true })

  useEffect(() => {
    let active = true
    pingBackend().then((result) => active && setState({ loading: false, ...result }))
    return () => {
      active = false
    }
  }, [])

  if (state.loading) return <p>Checking backend at {BASE_URL}…</p>
  if (state.reachable) {
    return <p className="ok">Backend reachable at {BASE_URL} (HTTP {state.status}, no CORS error).</p>
  }
  return <p className="error">Backend not reachable at {BASE_URL}: {state.message}</p>
}
