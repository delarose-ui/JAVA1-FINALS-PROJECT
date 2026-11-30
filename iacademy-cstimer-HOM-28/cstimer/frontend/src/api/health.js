import { request, ApiError } from './client.js'

/**
 * Test call used by the placeholder page. GET /api/users/me needs a token, so without one the backend
 * answers 401 with a JSON body. Receiving that answer in the browser proves the request was not blocked by CORS.
 * Returns { reachable: true, status } or { reachable: false, message }.
 */
export async function pingBackend() {
  try {
    await request('/api/users/me', { auth: false })
    return { reachable: true, status: 200 }
  } catch (error) {
    if (error instanceof ApiError && error.status > 0) return { reachable: true, status: error.status }
    return { reachable: false, message: error.message }
  }
}
