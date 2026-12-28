import { useCallback, useEffect, useRef, useState } from 'react'
import { TimerController } from '../timer/TimerController.js'
import { PHASE } from '../timer/timerMachine.js'
import { isTypingTarget } from '../utils/typingTarget.js'

/**
 * Connects the timer state machine to the keyboard, touch and the screen.
 *
 * - Space and touch on `areaRef` arm and start the timer; while running any key stops it.
 * - Keys typed in a text field, and all keys while `enabled` is false (dialog open, typing mode), are ignored.
 * - Space's default action is always prevented, so a focused button is never "clicked" by the timer key.
 * - The display is refreshed with requestAnimationFrame. Times are performance.now() differences, so a tab that
 *   was in the background still gets the right final time.
 *
 * @returns { phase, elapsed, state, abort } (abort discards a running solve without saving it)
 */
export function useTimer({ enabled = true, inspectionEnabled = false, onSolveFinished, areaRef }) {
  const finishRef = useRef(onSolveFinished)
  finishRef.current = onSolveFinished
  const enabledRef = useRef(enabled)
  enabledRef.current = enabled

  const [state, setState] = useState(null)
  const [elapsed, setElapsed] = useState(0)
  const controllerRef = useRef(null)
  if (controllerRef.current === null) {
    controllerRef.current = new TimerController({
      onChange: (next) => setState(next),
      onFinish: (result) => finishRef.current && finishRef.current(result),
    })
  }
  const controller = controllerRef.current
  const timerState = state ?? controller.state

  useEffect(() => {
    if (timerState.phase === PHASE.IDLE) controller.setInspection(inspectionEnabled)
  }, [controller, inspectionEnabled, timerState.phase])

  // Keyboard.
  useEffect(() => {
    function onKeyDown(event) {
      if (isTypingTarget(event.target)) return
      const phase = controller.state.phase
      if (!enabledRef.current && phase !== PHASE.RUNNING) return
      if (event.code === 'Space' || event.key === ' ') {
        event.preventDefault()
        if (event.repeat) return
        if (document.activeElement && document.activeElement !== document.body) document.activeElement.blur()
        controller.press()
      } else if (event.key === 'Escape' && phase !== PHASE.RUNNING) {
        controller.cancel()
      } else if (phase === PHASE.RUNNING) {
        event.preventDefault()
        controller.otherKeyDown()
      }
    }
    function onKeyUp(event) {
      if (isTypingTarget(event.target)) return
      if (event.code === 'Space' || event.key === ' ') {
        event.preventDefault()
        controller.release()
      } else {
        controller.otherKeyUp()
      }
    }
    window.addEventListener('keydown', onKeyDown, true)
    window.addEventListener('keyup', onKeyUp, true)
    return () => {
      window.removeEventListener('keydown', onKeyDown, true)
      window.removeEventListener('keyup', onKeyUp, true)
    }
  }, [controller])

  // Touch: holding the timer area works like Space.
  useEffect(() => {
    const area = areaRef && areaRef.current
    if (!area) return undefined
    function onTouchStart(event) {
      if (!enabledRef.current && controller.state.phase !== PHASE.RUNNING) return
      if (event.target.closest && event.target.closest('button, a, input, select, textarea')) return
      event.preventDefault()
      controller.press()
    }
    function onTouchEnd(event) {
      if (event.cancelable) event.preventDefault()
      controller.release()
    }
    area.addEventListener('touchstart', onTouchStart, { passive: false })
    area.addEventListener('touchend', onTouchEnd, { passive: false })
    area.addEventListener('touchcancel', onTouchEnd, { passive: false })
    return () => {
      area.removeEventListener('touchstart', onTouchStart)
      area.removeEventListener('touchend', onTouchEnd)
      area.removeEventListener('touchcancel', onTouchEnd)
    }
  }, [areaRef, controller])

  // Live display while running or inspecting.
  const live = timerState.phase === PHASE.RUNNING || timerState.inspectionStart !== null
  useEffect(() => {
    if (!live) {
      setElapsed(controller.elapsed())
      return undefined
    }
    let frame
    const loop = () => {
      setElapsed(controller.elapsed())
      frame = requestAnimationFrame(loop)
    }
    loop()
    return () => cancelAnimationFrame(frame)
  }, [controller, live, timerState.phase])

  useEffect(() => () => controller.dispose(), [controller])

  const abort = useCallback(() => controller.abort(), [controller])

  return { phase: timerState.phase, elapsed, state: timerState, abort }
}
