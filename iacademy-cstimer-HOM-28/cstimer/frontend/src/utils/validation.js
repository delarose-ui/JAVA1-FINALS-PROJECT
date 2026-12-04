// Client-side checks that run before a request is sent. The backend validates again; these only save a round trip.
// The register rules and messages mirror RegisterRequest on the backend.

import { MAX_LENGTH, passwordRequirementError } from './passwordStrength.js'

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/** Returns an object of { field: message }. Empty object means the form is valid. */
export function validateLogin({ email, password }) {
  const errors = {}
  const trimmedEmail = (email || '').trim()
  if (!trimmedEmail) errors.email = 'Email is required'
  else if (!EMAIL_PATTERN.test(trimmedEmail)) errors.email = 'Enter a valid email address'
  if (!password) errors.password = 'Password is required'
  return errors
}

function validateName(value, label) {
  const name = (value || '').trim()
  if (!name) return `${label} is mandatory`
  if (name.length > 30) return `${label} must contain 1–30 characters`
  return null
}

/**
 * Same rules as RegisterRequest: names 1–30 characters, email required and well formed (max 100),
 * password 8–30 characters with upper and lower case letters, a number and a symbol. confirmPassword is checked here only; the backend never sees it.
 */
export function validateRegister({ firstName, lastName, email, password, confirmPassword }) {
  const errors = {}

  const firstNameError = validateName(firstName, 'First name')
  if (firstNameError) errors.firstName = firstNameError
  const lastNameError = validateName(lastName, 'Last name')
  if (lastNameError) errors.lastName = lastNameError

  const trimmedEmail = (email || '').trim()
  if (!trimmedEmail) errors.email = 'Email is mandatory'
  else if (!EMAIL_PATTERN.test(trimmedEmail)) errors.email = 'Invalid email format'
  else if (trimmedEmail.length > 100) errors.email = 'Email must be at most 100 characters'

  if (!password) errors.password = 'Password is mandatory'
  else if (password.length > MAX_LENGTH) errors.password = `Password must be at most ${MAX_LENGTH} characters long`
  else if (passwordRequirementError(password)) errors.password = passwordRequirementError(password)

  if (!confirmPassword) errors.confirmPassword = 'Please confirm your password'
  else if (password !== confirmPassword) errors.confirmPassword = 'Passwords do not match'

  return errors
}
