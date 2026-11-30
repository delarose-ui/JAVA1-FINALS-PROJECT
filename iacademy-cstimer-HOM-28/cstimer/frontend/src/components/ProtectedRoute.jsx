import { Navigate, Outlet } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth.js'

/** Wraps routes that need a logged-in user. No token means /login; while the profile loads nothing is shown. */
export default function ProtectedRoute() {
  const { token, loading, logoutNotice } = useAuth()
  if (!token) return <Navigate to="/login" replace state={logoutNotice ?? undefined} />
  if (loading) return <p className="page">Loading…</p>
  return <Outlet />
}
