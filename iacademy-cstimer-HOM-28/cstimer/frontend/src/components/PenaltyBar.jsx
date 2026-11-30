import { useEffect, useRef } from 'react'
import { isTypingTarget } from '../utils/typingTarget.js'

/**
 * Quick actions for the last solve, like csTimer's links under the timer (HOM-27).
 * Shortcuts: Ctrl+1 OK, Ctrl+2 +2, Ctrl+3 DNF, Ctrl+Z delete last (with a confirm). Ignored in text fields and
 * while `enabled` is false (timer running, dialog open).
 */
export default function PenaltyBar({ lastSolve, enabled, onPenalty, onDelete }) {
  const handlers = useRef({})
  handlers.current = { lastSolve, enabled, onPenalty, onDelete }

  useEffect(() => {
    function onKeyDown(event) {
      const { lastSolve: solve, enabled: on, onPenalty: penalty, onDelete: remove } = handlers.current
      if (!on || !solve || !(event.ctrlKey || event.metaKey) || event.altKey || isTypingTarget(event.target)) return
      const key = event.key.toLowerCase()
      if (key === '1') penalty('NONE')
      else if (key === '2') penalty('PLUS_TWO')
      else if (key === '3') penalty('DNF')
      else if (key === 'z') remove()
      else return
      event.preventDefault()
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [])

  if (!lastSolve) return <div className="penalty-bar" aria-hidden="true" />
  const current = lastSolve.penalty
  return (
    <div className="penalty-bar" role="group" aria-label="Last solve">
      <button type="button" onClick={() => onPenalty('NONE')} aria-pressed={current === 'NONE'} title="Ctrl+1">OK</button>
      <button type="button" onClick={() => onPenalty('PLUS_TWO')} aria-pressed={current === 'PLUS_TWO'} title="Ctrl+2">+2</button>
      <button type="button" onClick={() => onPenalty('DNF')} aria-pressed={current === 'DNF'} title="Ctrl+3">DNF</button>
      <button type="button" className="danger" onClick={onDelete} title="Ctrl+Z">Delete</button>
    </div>
  )
}
