import { PHASE, inspectionCue, inspectionDisplay } from '../timer/timerMachine.js'
import { formatSolve, formatTime } from '../utils/timeFormat.js'

/**
 * The big digits (HOM-22). Colors come from the phase class: white idle, red holding, green ready, white running
 * (themed in index.css). With "hide time while solving" the running time shows as "Solving...".
 */
export default function TimerDisplay({ phase, elapsed, inspecting, precision, hideWhileRunning, lastSolve }) {
  let text
  let cue = null
  if (inspecting && phase !== PHASE.RUNNING) {
    text = inspectionDisplay(elapsed)
    cue = inspectionCue(elapsed)
  } else if (phase === PHASE.RUNNING) {
    text = hideWhileRunning ? 'Solving...' : formatTime(elapsed, precision)
  } else if (phase === PHASE.HOLDING || phase === PHASE.READY) {
    text = formatTime(0, precision)
  } else if (lastSolve) {
    text = formatSolve(lastSolve, precision)
  } else {
    text = formatTime(0, precision)
  }
  return (
    <div className={`timer-display phase-${phase.toLowerCase()}${inspecting ? ' inspecting' : ''}`}>
      <span className="timer-digits" aria-live={phase === PHASE.RUNNING ? 'off' : 'polite'}>{text}</span>
      <span className={`inspection-cue${cue ? ' visible' : ''}`} aria-live="assertive">{cue || ' '}</span>
    </div>
  )
}
