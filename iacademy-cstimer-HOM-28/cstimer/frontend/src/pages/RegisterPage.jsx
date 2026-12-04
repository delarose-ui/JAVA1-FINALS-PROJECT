import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { register } from '../api/auth.js'
import { ApiError } from '../api/client.js'
import FormField from '../components/FormField.jsx'
import PasswordStrengthMeter from '../components/PasswordStrengthMeter.jsx'
import { useAuth } from '../hooks/useAuth.js'
import { validateRegister } from '../utils/validation.js'

const EMPTY_FORM = { firstName: '', lastName: '', email: '', password: '', confirmPassword: '' }

export default function RegisterPage() {
  const navigate = useNavigate()
  const { token } = useAuth()
  const [form, setForm] = useState(EMPTY_FORM)
  const [fieldErrors, setFieldErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  // Already logged in: nothing to register.
  if (token) return <Navigate to="/" replace />

  // Returns a change handler for one field. Editing a field clears its own error message.
  function update(field) {
    return (value) => {
      setForm((current) => ({ ...current, [field]: value }))
      setFieldErrors((current) => (current[field] ? { ...current, [field]: undefined } : current))
    }
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (submitting) return

    const errors = validateRegister(form)
    setFieldErrors(errors)
    setFormError('')
    if (Object.keys(errors).length > 0) return

    setSubmitting(true)
    try {
      await register({
        firstName: form.firstName.trim(),
        lastName: form.lastName.trim(),
        email: form.email.trim(),
        password: form.password,
      })
      navigate('/login', { replace: true, state: { message: 'Account created, please log in' } })
    } catch (error) {
      if (error instanceof ApiError) {
        const serverFieldErrors = error.fieldErrors || {}
        if (Object.keys(serverFieldErrors).length > 0) {
          setFieldErrors(serverFieldErrors) // 400: the server named the fields.
        } else if (error.status === 409) {
          setFieldErrors({ email: error.message }) // Duplicate email: show it under the email field.
        } else {
          setFormError(error.message)
        }
      } else {
        setFormError('Something went wrong. Try again.')
      }
      setSubmitting(false) // The form keeps everything the user typed.
    }
  }

  return (
    <main className="auth-page">
      <form className="auth-card" onSubmit={handleSubmit} noValidate>
        <h1>csTimer</h1>
        <h2>Create an account</h2>

        {formError && (
          <p className="form-error" role="alert">
            {formError}
          </p>
        )}

        <FormField
          id="firstName"
          label="First name"
          autoComplete="given-name"
          autoFocus
          value={form.firstName}
          onChange={update('firstName')}
          error={fieldErrors.firstName}
        />
        <FormField
          id="lastName"
          label="Last name"
          autoComplete="family-name"
          value={form.lastName}
          onChange={update('lastName')}
          error={fieldErrors.lastName}
        />
        <FormField
          id="email"
          label="Email"
          type="email"
          autoComplete="email"
          value={form.email}
          onChange={update('email')}
          error={fieldErrors.email}
        />
        <FormField
          id="password"
          label="Password"
          type="password"
          autoComplete="new-password"
          value={form.password}
          onChange={update('password')}
          error={fieldErrors.password}
        />
        <PasswordStrengthMeter password={form.password} />
        <FormField
          id="confirmPassword"
          label="Confirm password"
          type="password"
          autoComplete="new-password"
          value={form.confirmPassword}
          onChange={update('confirmPassword')}
          error={fieldErrors.confirmPassword}
        />

        <button type="submit" disabled={submitting}>
          {submitting ? 'Creating account…' : 'Register'}
        </button>

        <p className="auth-switch">
          Already registered? <Link to="/login">Log in</Link>
        </p>
      </form>
    </main>
  )
}
