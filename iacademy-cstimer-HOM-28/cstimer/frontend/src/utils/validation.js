// Client-side checks that run before a request is sent. The backend validates again; these only save a round trip.
// The register rules and messages mirror RegisterRequest on the backend.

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
 * password 5–30 characters. confirmPassword is checked here only; the backend never sees it.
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
  else if (password.length < 5) errors.password = 'Password must be at least 5 characters long'
  else if (password.length > 30) errors.password = 'Password must be at most 30 characters long'

  if (!confirmPassword) errors.confirmPassword = 'Please confirm your password'
  else if (password !== confirmPassword) errors.confirmPassword = 'Passwords do not match'

  return errors
}
