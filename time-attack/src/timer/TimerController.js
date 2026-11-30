import { HOLD_MS, PHASE, initialTimerState, timerReducer } from './timerMachine.js'

/**
 * Runs the pure timer state machine with a real (or fake) clock. It owns the one timeout the machine needs
 * (HOLDING turns READY after 300 ms) and reports changes and finished solves through callbacks.
 * Used by the useTimer hook; tests drive it directly with Vitest's fake timers.
 */
export class TimerController {
  constructor({ now = () => performance.now(), wall = () => Date.now(), onChange = () => {}, onFinish = () => {} } = {}) {
    this.now = now
    this.wall = wall
    this.onChange = onChange
    this.onFinish = onFinish
    this.state = initialTimerState
    this.holdTimer = null
  }

  dispatch(type, extra = {}) {
    const before = this.state
    const after = timerReducer(before, { type, now: this.now(), wall: this.wall(), ...extra })
    if (after === before) return
    this.state = after
    if (after.phase === PHASE.HOLDING && before.phase !== PHASE.HOLDING) {
      clearTimeout(this.holdTimer)
      this.holdTimer = setTimeout(() => this.dispatch('TICK'), HOLD_MS)
    } else if (after.phase !== PHASE.HOLDING) {
      clearTimeout(this.holdTimer)
    }
    this.onChange(after)
    if (after.phase === PHASE.STOPPED && before.phase === PHASE.RUNNING) this.onFinish(after.result)
  }

  press() { this.dispatch('PRESS') }
  release() { this.dispatch('RELEASE') }
  otherKeyDown() { this.dispatch('OTHER_KEY_DOWN') }
  otherKeyUp() { this.dispatch('OTHER_KEY_UP') }
  cancel() { this.dispatch('CANCEL') }
  /** Discard a running solve without saving it (Time Attack: the countdown hit zero). */
  abort() { this.dispatch('ABORT') }
  setInspection(enabled) { this.dispatch('SET_INSPECTION', { enabled }) }

  /** Milliseconds since the solve started (RUNNING) or since inspection started (INSPECTING/HOLDING/READY). */
  elapsed() {
    const { phase, startTime, inspectionStart, result } = this.state
    if (phase === PHASE.RUNNING) return this.now() - startTime
    if (inspectionStart !== null) return this.now() - inspectionStart
    if (phase === PHASE.STOPPED && result) return result.timeMs
    return 0
  }

  dispose() {
    clearTimeout(this.holdTimer)
  }
}
