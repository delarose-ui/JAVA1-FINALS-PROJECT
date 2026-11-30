import { getToken } from '../utils/tokenStorage.js'

export const BASE_URL = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/+$/, '')

/**
 * Error thrown for every failed request. Mirrors the backend's JSON error format:
 * { status, message, timeStamp, fieldErrors: { field: "message" } }.
 * status is 0 when the server could not be reached at all (network error, CORS, server down).
 */
export class ApiError extends Error {
  constructor(status, message, fieldErrors = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

// 401 handling hook. The route guard (HOM-17) registers a function here that logs the user out and
// redirects to /login. Use setUnauthorizedHandler directly, or the useUnauthorizedHandler hook in components.
let unauthorizedHandler = null

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

async function parseBody(response) {
  if (response.status === 204) return null
  const type = response.headers.get('content-type') || ''
  if (!type.includes('json')) return null
  try {
    return await response.json()
  } catch {
    return null
  }
}

/**
 * Sends a request to the backend.
 *   request('/api/users/me')
 *   request('/api/auth/login', { method: 'POST', body: { email, password }, auth: false })
 * body may be a FormData (file upload); anything else is sent as JSON. raw: true returns the Response itself on
 * success, for file downloads.
 * auth (default true) adds the Authorization header when a token is stored. Pass auth: false for public
 * routes: a 401 from them (wrong password) is a normal error, not an expired session.
 */
export async function request(path, { method = 'GET', body, auth = true, signal, raw = false } = {}) {
  const headers = { Accept: raw ? '*/*' : 'application/json' }
  const isForm = typeof FormData !== 'undefined' && body instanceof FormData
  if (body !== undefined && !isForm) headers['Content-Type'] = 'application/json'
  const token = auth ? getToken() : null
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  try {
    response = await fetch(`${BASE_URL}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
      signal,
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(0, 'Cannot reach the server. Check that the backend is running.')
  }

  if (raw && response.ok) return response // the caller reads the body itself (file downloads)
  const data = await parseBody(response)
  if (response.ok) return data

  const error = new ApiError(
    response.status,
    (data && data.message) || `Request failed (${response.status})`,
    (data && data.fieldErrors) || {},
  )
  if (response.status === 401 && auth && unauthorizedHandler) unauthorizedHandler(error)
  throw error
}
