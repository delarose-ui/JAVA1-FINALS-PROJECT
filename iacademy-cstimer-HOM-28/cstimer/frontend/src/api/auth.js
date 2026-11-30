import { request, ApiError } from './client.js'

/** POST /api/auth/login. Resolves to the JWT string. Rejects with ApiError (401 "Invalid email or password", 400 field errors). */
export async function login(email, password) {
  const data = await request('/api/auth/login', { method: 'POST', body: { email, password }, auth: false })
  if (!data || !data.token) throw new ApiError(0, 'The server sent an unexpected answer. Try again.')
  return data.token
}

/**
 * POST /api/auth/register. The backend answers 201 with an empty body, so this resolves to nothing.
 * Rejects with ApiError: 400 with fieldErrors, or 409 "Email already taken".
 */
export async function register({ firstName, lastName, email, password }) {
  await request('/api/auth/register', {
    method: 'POST',
    body: { firstName, lastName, email, password },
    auth: false,
  })
}
