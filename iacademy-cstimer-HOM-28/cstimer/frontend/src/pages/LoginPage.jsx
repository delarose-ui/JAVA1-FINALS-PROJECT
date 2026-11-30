import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { login } from '../api/auth.js'
import { ApiError } from '../api/client.js'
import { useAuth } from '../hooks/useAuth.js'
import { validateLogin } from '../utils/validation.js'

export default function LoginPage() {
  const navigate = useNavigate()
  const { token: existingToken, signIn } = useAuth()
  const location = useLocation()
  // One-time message passed by the app: "Account created, please log in" (after registering) or "Session expired, ...".
  const notice = location.state && location.state.message
  const noticeClass = location.state && location.state.variant === 'warning' ? 'form-warning' : 'form-success'
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  // Already logged in: nothing to do here.
  if (existingToken) return <Navigate to="/" replace />

  async function handleSubmit(event) {
    event.preventDefault() // Enter in either field submits this form; no page reload.
    if (submitting) return

    const errors = validateLogin({ email, password })
    setFieldErrors(errors)
    setFormError('')
    if (Object.keys(errors).length > 0) return

    setSubmitting(true)
    try {
      const token = await login(email.trim(), password)
      signIn(token)
      navigate('/', { replace: true })
    } catch (error) {
      if (error instanceof ApiError) {
        const serverFieldErrors = error.fieldErrors || {}
        setFieldErrors(serverFieldErrors)
        // A 400 already comes with per-field messages; otherwise show the server's message (e.g. wrong password).
        setFormError(Object.keys(serverFieldErrors).length > 0 ? '' : error.message)
      } else {
        setFormError('Something went wrong. Try again.')
      }
      setSubmitting(false) // The email field keeps its value.
    }
  }

  return (
    <main className="auth-page">
      <form className="auth-card" onSubmit={handleSubmit} noValidate>
        <h1>csTimer</h1>
        <h2>Log in</h2>

        {notice && !formError && (
          <p className={noticeClass} role="status">
            {notice}
          </p>
        )}

        {formError && (
          <p className="form-error" role="alert">
            {formError}
          </p>
        )}

        <label htmlFor="email">Email</label>
        <input
          id="email"
          type="email"
          autoComplete="email"
          autoFocus
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          aria-invalid={Boolean(fieldErrors.email)}
          aria-describedby={fieldErrors.email ? 'email-error' : undefined}
        />
        {fieldErrors.email && (
          <p id="email-error" className="field-error">
            {fieldErrors.email}
          </p>
        )}

        <label htmlFor="password">Password</label>
        <input
          id="password"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          aria-invalid={Boolean(fieldErrors.password)}
          aria-describedby={fieldErrors.password ? 'password-error' : undefined}
        />
        {fieldErrors.password && (
          <p id="password-error" className="field-error">
            {fieldErrors.password}
          </p>
        )}

        <button type="submit" disabled={submitting}>
          {submitting ? 'Logging in…' : 'Log in'}
        </button>

        <p className="auth-switch">
          No account? <Link to="/register">Register</Link>
        </p>
      </form>
    </main>
  )
}
