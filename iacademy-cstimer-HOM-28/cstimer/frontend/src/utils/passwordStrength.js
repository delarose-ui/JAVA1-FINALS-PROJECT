// Password strength scoring and advice for the register form.
// The hard rules (REQUIRED_RULES) mirror PasswordPolicy on the backend, keep the two in step.
// The extra rules only affect the meter and the advice, they never block registering.

export const MIN_LENGTH = 8
export const MAX_LENGTH = 30
export const RECOMMENDED_LENGTH = 12

const COMMON_PATTERN = /password|passw0rd|qwerty|asdf|1234|abcd|letmein|cstimer|iloveyou/i

const REQUIRED_RULES = [
  { id: 'length', ok: (pw) => pw.length >= MIN_LENGTH, tip: `Use at least ${MIN_LENGTH} characters.` },
  { id: 'lower', ok: (pw) => /[a-z]/.test(pw), tip: 'Add a lowercase letter.' },
  { id: 'upper', ok: (pw) => /[A-Z]/.test(pw), tip: 'Add an uppercase letter.' },
  { id: 'digit', ok: (pw) => /\d/.test(pw), tip: 'Add a number.' },
  { id: 'symbol', ok: (pw) => /[^A-Za-z0-9]/.test(pw), tip: 'Add a symbol such as ! @ # $ % & *.' },
]

const EXTRA_RULES = [
  { id: 'long', ok: (pw) => pw.length >= RECOMMENDED_LENGTH, tip: `Longer is stronger: aim for ${RECOMMENDED_LENGTH} or more characters.` },
  { id: 'repeat', ok: (pw) => !/(.)\1{2,}/.test(pw), tip: 'Avoid repeating the same character (like aaa).' },
  { id: 'common', ok: (pw) => !COMMON_PATTERN.test(pw), tip: 'Avoid common words and patterns like "password" or "1234".' },
]

export const LEVELS = ['Very weak', 'Weak', 'Fair', 'Good', 'Strong']

/**
 * Returns { level (0-4), label, tips[], meetsRequirements }.
 * Level 4 (Strong) needs every required rule plus every extra rule.
 */
export function evaluatePassword(password) {
  const pw = password || ''
  if (!pw) return { level: 0, label: '', tips: [], meetsRequirements: false, empty: true }

  const requiredFailed = REQUIRED_RULES.filter((rule) => !rule.ok(pw))
  const extraFailed = EXTRA_RULES.filter((rule) => !rule.ok(pw))
  const meetsRequirements = requiredFailed.length === 0

  let level
  if (!meetsRequirements) level = requiredFailed.length >= 3 ? 0 : 1
  else if (extraFailed.length === 0) level = 4
  else if (extraFailed.length === 1) level = 3
  else level = 2

  return {
    level,
    label: LEVELS[level],
    tips: [...requiredFailed, ...extraFailed].map((rule) => rule.tip),
    meetsRequirements,
    empty: false,
  }
}

/** The first thing wrong with a password that breaks a required rule, or null. Used by validateRegister. */
export function passwordRequirementError(password) {
  const failed = REQUIRED_RULES.filter((rule) => !rule.ok(password || ''))
  if (failed.length === 0) return null
  return `Password is too weak. ${failed.map((rule) => rule.tip).join(' ')}`
}
