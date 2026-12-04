import { evaluatePassword } from '../utils/passwordStrength.js'

const COLORS = ['#ff7b7b', '#ff9f5a', '#f5d04c', '#9ad66b', '#4cd08a']

// A strength bar, a label and a short list of what to improve. Shown under the register password field.
export default function PasswordStrengthMeter({ password }) {
  const { level, label, tips, empty } = evaluatePassword(password)

  if (empty) {
    return (
      <p className="strength-hint">
        Use 12 or more characters with upper and lower case letters, numbers and symbols.
      </p>
    )
  }

  return (
    <div className="strength" aria-live="polite">
      <div className="strength-bar" aria-hidden="true">
        {COLORS.map((color, i) => (
          <span key={color} style={{ background: i <= level ? COLORS[level] : undefined }} />
        ))}
      </div>
      <p className="strength-label" style={{ color: COLORS[level] }}>
        Password strength: {label}
      </p>
      {tips.length > 0 && (
        <ul className="strength-tips">
          {tips.map((tip) => (
            <li key={tip}>{tip}</li>
          ))}
        </ul>
      )}
    </div>
  )
}
