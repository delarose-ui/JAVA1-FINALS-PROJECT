import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { fetchMe } from '../api/users.js'
import { AuthContext } from '../hooks/useAuth.js'
import { useUnauthorizedHandler } from '../hooks/useUnauthorizedHandler.js'
import { TOKEN_KEY, clearToken, getToken, setToken } from '../utils/tokenStorage.js'

export const SESSION_EXPIRED_MESSAGE = 'Session expired, please log in again'

/**
 * Holds the JWT and the current user (loaded from GET /api/users/me) for the whole app.
 * Must sit inside <BrowserRouter>, because it redirects to /login when the session ends.
 */
export default function AuthProvider({ children }) {
  const navigate = useNavigate()
  const [token, setTokenState] = useState(getToken) // read once from storage, so a page reload keeps the user logged in
  const [user, setUser] = useState(null)
  const [profileLoaded, setProfileLoaded] = useState(false)
  const [profileAttempt, setProfileAttempt] = useState(0)
  // Why the user was logged out, for the login page. ProtectedRoute's redirect carries it, because clearing the
  // token makes ProtectedRoute redirect too, and its redirect would otherwise replace the one with the message.
  const [logoutNotice, setLogoutNotice] = useState(null)

  // Load the current user whenever the token changes (page load, login).
  useEffect(() => {
    if (!token) {
      setUser(null)
      setProfileLoaded(false)
      return undefined
    }
    let active = true
    setProfileLoaded(false)
    let retry
    fetchMe()
      .then((me) => active && setUser(me))
      .catch((error) => {
        // A 401 is handled globally below (logout and redirect). Any other failure (server down) keeps the
        // user logged in and tries again in 5 seconds, so the name appears once the server is back.
        if (active && error.status !== 401) retry = setTimeout(() => setProfileAttempt((n) => n + 1), 5000)
      })
      .finally(() => active && setProfileLoaded(true))
    return () => {
      active = false
      clearTimeout(retry)
    }
  }, [token, profileAttempt])

  const signIn = useCallback((newToken) => {
    setLogoutNotice(null)
    setToken(newToken)
    setTokenState(newToken)
  }, [])

  const signOut = useCallback(() => {
    setLogoutNotice(null)
    clearToken()
    setTokenState(null)
    setUser(null)
    navigate('/login', { replace: true }) // replace: the back button must not return to the timer
  }, [navigate])

  // Global 401 handling: an authenticated request was rejected, so the token is expired or invalidated
  // (for example after a password change).
  const handleUnauthorized = useCallback(() => {
    if (!getToken()) return // Already logged out (several requests can fail at once).
    const notice = { message: SESSION_EXPIRED_MESSAGE, variant: 'warning' }
    clearToken()
    setLogoutNotice(notice)
    setTokenState(null)
    setUser(null)
    navigate('/login', { replace: true, state: notice })
  }, [navigate])
  useUnauthorizedHandler(handleUnauthorized)

  // Log out or in from another tab: follow the stored token.
  useEffect(() => {
    function onStorage(event) {
      if (event.key === TOKEN_KEY || event.key === null) setTokenState(getToken())
    }
    window.addEventListener('storage', onStorage)
    return () => window.removeEventListener('storage', onStorage)
  }, [])

  // Back/forward cache: a restored page must not show the timer to someone who has logged out.
  useEffect(() => {
    function onPageShow(event) {
      if (event.persisted && !getToken()) window.location.reload()
    }
    window.addEventListener('pageshow', onPageShow)
    return () => window.removeEventListener('pageshow', onPageShow)
  }, [])

  const value = useMemo(
    () => ({ token, user, loading: Boolean(token) && !profileLoaded, logoutNotice, signIn, signOut }),
    [token, user, profileLoaded, logoutNotice, signIn, signOut],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
