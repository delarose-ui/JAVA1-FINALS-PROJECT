import { useState } from 'react'
import { parseManualTime } from '../utils/parseManualTime.js'

/** csTimer's "typing" mode (HOM-35): type a time, Enter saves it with the current scramble. */
export default function TypingEntry({ onSubmit, disabled }) {
  const [text, setText] = useState('')
  const [error, setError] = useState(null)

  function submit(event) {
    event.preventDefault()
    try {
      const parsed = parseManualTime(text)
      setError(null)
      setText('')
      onSubmit(parsed)
    } catch (e) {
      setError(e.message)
    }
  }

  return (
    <form className="typing-entry" onSubmit={submit} noValidate>
      <label htmlFor="typed-time" className="visually-hidden">Time</label>
      <input
        id="typed-time"
        type="text"
        inputMode="decimal"
        autoComplete="off"
        placeholder="12.34"
        value={text}
        disabled={disabled}
        onChange={(e) => setText(e.target.value)}
        aria-invalid={error ? 'true' : 'false'}
        aria-describedby="typed-time-help"
      />
      <p id="typed-time-help" className={error ? 'field-error' : 'hint'} role={error ? 'alert' : undefined}>
        {error || 'Enter saves. Formats: 12.34, 1:02.45, 1234, 12.34+ or DNF'}
      </p>
    </form>
  )
}
