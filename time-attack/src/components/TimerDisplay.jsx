import { PHASE, inspectionCue, inspectionDisplay } from '../timer/timerMachine.js'
import { formatSolve, formatTime } from '../utils/timeFormat.js'

/**
 * The big digits (HOM-22). Colors come from the phase class: white idle, red holding, green ready, white running
 * (themed in index.css). With "hide time while solving" the running time shows as "Solving...".
 * In Time Attack, `limitMs` is the tier's limit: the digits count down from it while running and show it while waiting.
 */
export default function TimerDisplay({ phase, elapsed, inspecting, precision, hideWhileRunning, lastSolve, limitMs = null }) {
  let text
  let cue = null
  if (inspecting && phase !== PHASE.RUNNING) {
    text = inspectionDisplay(elapsed)
    cue = inspectionCue(elapsed)
  } else if (limitMs !== null && phase === PHASE.RUNNING) {
    text = formatTime(Math.max(0, limitMs - elapsed), precision)
  } else if (limitMs !== null && phase !== PHASE.STOPPED) {
    text = formatTime(limitMs, precision)
  } else if (phase === PHASE.RUNNING) {
    text = hideWhileRunning ? 'Solving...' : formatTime(elapsed, precision)
  } else if (phase === PHASE.HOLDING || phase === PHASE.READY) {
    text = formatTime(0, precision)
  } else if (lastSolve) {
    text = formatSolve(lastSolve, precision)
  } else {
    text = formatTime(0, precision)
  }
  const urgent = limitMs !== null && phase === PHASE.RUNNING && limitMs - elapsed < 5000
  return (
    <div className={`timer-display phase-${phase.toLowerCase()}${inspecting ? ' inspecting' : ''}${urgent ? ' urgent' : ''}`}>
      <span className="timer-digits" aria-live={phase === PHASE.RUNNING ? 'off' : 'polite'}>{text}</span>
      <span className={`inspection-cue${cue ? ' visible' : ''}`} aria-live="assertive">{cue || ' '}</span>
    </div>
  )
}
