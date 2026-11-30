// Where the JWT lives. Decision (HOM-14): localStorage, so a page refresh keeps the user logged in
// for the token lifetime (8 hours). Tradeoff: any script that runs on the page (XSS) can read it.
// Mitigations: React escapes output, the app has no dangerouslySetInnerHTML, and the token expires.
// Every read and write goes through this file, so switching storage later means changing only this file.

export const TOKEN_KEY = 'cstimer.token'

export function getToken() {
  try {
    return localStorage.getItem(TOKEN_KEY)
  } catch {
    return null // storage blocked (private mode, disabled cookies)
  }
}

export function setToken(token) {
  try {
    localStorage.setItem(TOKEN_KEY, token)
  } catch {
    // Ignore: the user simply has to log in again after a refresh.
  }
}

export function clearToken() {
  try {
    localStorage.removeItem(TOKEN_KEY)
  } catch {
    // Ignore.
  }
}

/**
 * The user id inside a JWT ("uid" claim), read without verifying the signature. Only used to keep data on this
 * device apart per account (the retry queue), never for security. Returns null for a missing or malformed token.
 */
export function tokenUserId(token) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    const claims = JSON.parse(atob(payload.padEnd(payload.length + ((4 - (payload.length % 4)) % 4), '=')))
    return claims.uid ?? claims.sub ?? null
  } catch {
    return null
  }
}
