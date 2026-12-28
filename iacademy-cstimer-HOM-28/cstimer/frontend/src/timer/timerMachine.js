// The spacebar timer as a pure state machine (HOM-22), with optional WCA inspection (HOM-34).
// No React and no real clock: every event carries `now` (a performance.now() reading, in ms) and `wall`
// (Date.now(), used only for the solve's date), so the logic can be unit tested with plain numbers.
//
// Without inspection:
//
//   IDLE --press--> HOLDING (red) --held 300 ms (TICK)--> READY (green) --release--> RUNNING
//   HOLDING --release before 300 ms--> IDLE        HOLDING/READY --Escape--> IDLE
//   RUNNING --any key or touch--> STOPPED (onSolveFinished) --key released--> IDLE
//
// With inspection on:
//
//   IDLE --press--> INSPECTING (15 s countdown starts; the release of this same press does nothing)
//   INSPECTING --press--> HOLDING --held 300 ms--> READY --release--> RUNNING
//   HOLDING --release before 300 ms--> INSPECTING (the countdown keeps running)
//   INSPECTING/HOLDING/READY --Escape--> IDLE (inspection cancelled, nothing saved)
//
//   The penalty is decided by how long inspection lasted when the solve starts (on the release):
//   up to and including 15.000 s none, over 15 s up to and including 17.000 s +2, over 17 s DNF.
//
// ABORT (Time Attack only): RUNNING --countdown reached zero--> IDLE, and the solve is discarded.
//
// "press" is Space down (auto-repeat ignored) or a touch on the timer area; "release" is Space up or the
// touch ending. While RUNNING every key, Escape included, stops the timer.

export const HOLD_MS = 300
export const INSPECTION_MS = 15_000
export const INSPECTION_DNF_MS = 17_000

export const PHASE = Object.freeze({
  IDLE: 'IDLE',
  INSPECTING: 'INSPECTING',
  HOLDING: 'HOLDING',
  READY: 'READY',
  RUNNING: 'RUNNING',
  STOPPED: 'STOPPED',
})

export const initialTimerState = Object.freeze({
  phase: PHASE.IDLE,
  inspectionEnabled: false,
  pressStart: null, // when the current hold began
  inspectionStart: null, // when inspection began, null when not inspecting
  ignoreNextRelease: false, // the release of the press that started inspection
  startTime: null, // performance.now() when the solve started
  startWall: null, // Date.now() when the solve started
  penalty: 'NONE', // decided by inspection when the solve starts
  result: null, // { timeMs, startedAt, penalty } once STOPPED
})

/** Penalty for a solve started `elapsedMs` after inspection began. */
export function inspectionPenalty(elapsedMs) {
  if (elapsedMs > INSPECTION_DNF_MS) return 'DNF'
  if (elapsedMs > INSPECTION_MS) return 'PLUS_TWO'
  return 'NONE'
}

/** What the display shows during inspection: "15" counting down to "1", then "+2", then "DNF". */
export function inspectionDisplay(elapsedMs) {
  const penalty = inspectionPenalty(elapsedMs)
  if (penalty === 'DNF') return 'DNF'
  if (penalty === 'PLUS_TWO') return '+2'
  return String(Math.max(1, Math.ceil((INSPECTION_MS - elapsedMs) / 1000)))
}

/** csTimer's spoken cues, shown as a flash: "8s!" after 8 s and "12s!" after 12 s of inspection. */
export function inspectionCue(elapsedMs) {
  if (elapsedMs >= 12_000 && elapsedMs < 15_000) return '12s!'
  if (elapsedMs >= 8_000 && elapsedMs < 12_000) return '8s!'
  return null
}

export function timerReducer(state, event) {
  const { phase } = state
  switch (event.type) {
    case 'SET_INSPECTION':
      // Only takes effect from IDLE, so a change in the settings never breaks a solve in progress.
      if (phase !== PHASE.IDLE || state.inspectionEnabled === Boolean(event.enabled)) return state
      return { ...state, inspectionEnabled: Boolean(event.enabled) }

    case 'PRESS':
      if (phase === PHASE.IDLE) {
        if (state.inspectionEnabled) {
          return { ...state, phase: PHASE.INSPECTING, inspectionStart: event.now, ignoreNextRelease: true, result: null }
        }
        return { ...state, phase: PHASE.HOLDING, pressStart: event.now, result: null }
      }
      if (phase === PHASE.INSPECTING) return { ...state, phase: PHASE.HOLDING, pressStart: event.now }
      if (phase === PHASE.RUNNING) return stop(state, event)
      return state // HOLDING, READY, STOPPED: a second press changes nothing

    case 'TICK':
      if (phase === PHASE.HOLDING && event.now - state.pressStart >= HOLD_MS) return { ...state, phase: PHASE.READY }
      return state

    case 'RELEASE':
      if (state.ignoreNextRelease) return { ...state, ignoreNextRelease: false }
      if (phase === PHASE.HOLDING) {
        // Released too early: back to where the hold started.
        return { ...state, phase: state.inspectionStart === null ? PHASE.IDLE : PHASE.INSPECTING, pressStart: null }
      }
      if (phase === PHASE.READY) {
        const penalty = state.inspectionStart === null ? 'NONE' : inspectionPenalty(event.now - state.inspectionStart)
        return {
          ...state,
          phase: PHASE.RUNNING,
          pressStart: null,
          inspectionStart: null,
          startTime: event.now,
          startWall: event.wall,
          penalty,
        }
      }
      if (phase === PHASE.STOPPED) return { ...state, phase: PHASE.IDLE }
      return state

    case 'OTHER_KEY_DOWN':
      return phase === PHASE.RUNNING ? stop(state, event) : state

    case 'OTHER_KEY_UP':
      return phase === PHASE.STOPPED ? { ...state, phase: PHASE.IDLE } : state

    case 'ABORT':
      // Time Attack ran out of time: throw the running solve away. Nothing is saved (no STOPPED, no result).
      if (phase === PHASE.RUNNING) return { ...initialTimerState, inspectionEnabled: state.inspectionEnabled }
      return state

    case 'CANCEL':
      if (phase === PHASE.INSPECTING || phase === PHASE.HOLDING || phase === PHASE.READY) {
        return { ...state, phase: PHASE.IDLE, pressStart: null, inspectionStart: null, ignoreNextRelease: false }
      }
      return state

    default:
      return state
  }
}

function stop(state, event) {
  const timeMs = Math.max(1, Math.round(event.now - state.startTime))
  return {
    ...state,
    phase: PHASE.STOPPED,
    result: { timeMs, startedAt: state.startWall, penalty: state.penalty },
  }
}
