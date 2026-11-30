import { request } from './client.js'

/** GET /api/users/me. Resolves to { id, firstName, lastName, email }. A 401 means the token is missing, expired or invalidated. */
export function fetchMe() {
  return request('/api/users/me')
}
