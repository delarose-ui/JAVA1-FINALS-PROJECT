import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { TimerController } from './TimerController.js'
import {
  HOLD_MS, PHASE, initialTimerState, inspectionCue, inspectionDisplay, inspectionPenalty, timerReducer,
} from './timerMachine.js'

// The controller reads the clock through Date.now(), which Vitest's fake timers control, so these tests never wait.
function makeTimer({ inspection = false } = {}) {
  const finished = []
  const controller = new TimerController({ now: () => Date.now(), wall: () => Date.now(), onFinish: (r) => finished.push(r) })
  if (inspection) controller.setInspection(true)
  return { controller, finished }
}

beforeEach(() => {
  vi.useFakeTimers()
  vi.setSystemTime(new Date('2026-11-30T08:00:00Z'))
})
afterEach(() => vi.useRealTimers())

describe('timer state machine (HOM-22)', () => {
  it('a hold shorter than 300 ms does nothing', () => {
    const { controller, finished } = makeTimer()
    controller.press()
    expect(controller.state.phase).toBe(PHASE.HOLDING)
    vi.advanceTimersByTime(HOLD_MS - 1)
    expect(controller.state.phase).toBe(PHASE.HOLDING)
    controller.release()
    expect(controller.state.phase).toBe(PHASE.IDLE)
    vi.advanceTimersByTime(1000)
    expect(controller.state.phase).toBe(PHASE.IDLE)
    expect(finished).toEqual([])
  })

  it('a hold of 300 ms arms (READY) and the release starts the timer', () => {
    const { controller } = makeTimer()
    controller.press()
    vi.advanceTimersByTime(HOLD_MS)
    expect(controller.state.phase).toBe(PHASE.READY)
    controller.release()
    expect(controller.state.phase).toBe(PHASE.RUNNING)
  })

  it('any key stops it, and the time is the clock difference', () => {
    const { controller, finished } = makeTimer()
    controller.press()
    vi.advanceTimersByTime(500)
    controller.release()
    vi.advanceTimersByTime(12_345)
    expect(controller.elapsed()).toBe(12_345)
    controller.otherKeyDown()
    expect(controller.state.phase).toBe(PHASE.STOPPED)
    expect(finished).toEqual([{ timeMs: 12_345, startedAt: Date.parse('2026-11-30T08:00:00.500Z'), penalty: 'NONE' }])
    controller.otherKeyUp()
    expect(controller.state.phase).toBe(PHASE.IDLE)
  })

  it('Space also stops it, and its release goes back to IDLE without arming again', () => {
    const { controller, finished } = makeTimer()
    controller.press(); vi.advanceTimersByTime(300); controller.release()
    vi.advanceTimersByTime(9_000)
    controller.press()
    expect(finished).toHaveLength(1)
    expect(finished[0].timeMs).toBe(9_000)
    controller.release()
    expect(controller.state.phase).toBe(PHASE.IDLE)
  })

  it('Escape cancels while holding or ready', () => {
    const { controller } = makeTimer()
    controller.press()
    controller.cancel()
    expect(controller.state.phase).toBe(PHASE.IDLE)
    controller.press(); vi.advanceTimersByTime(400)
    expect(controller.state.phase).toBe(PHASE.READY)
    controller.cancel()
    expect(controller.state.phase).toBe(PHASE.IDLE)
    controller.release() // the release after a cancel starts nothing
    expect(controller.state.phase).toBe(PHASE.IDLE)
  })

  it('a second press while holding does not restart the hold', () => {
    const { controller } = makeTimer()
    controller.press()
    vi.advanceTimersByTime(200)
    controller.press()
    vi.advanceTimersByTime(100)
    expect(controller.state.phase).toBe(PHASE.READY)
  })

  it('the reducer is pure: unknown events and events in the wrong phase return the same state', () => {
    expect(timerReducer(initialTimerState, { type: 'NOPE', now: 0 })).toBe(initialTimerState)
    expect(timerReducer(initialTimerState, { type: 'RELEASE', now: 0 })).toBe(initialTimerState)
    expect(timerReducer(initialTimerState, { type: 'OTHER_KEY_DOWN', now: 0 })).toBe(initialTimerState)
  })
})

describe('inspection (HOM-34)', () => {
  /** Inspect for `inspectMs`, then hold 300 ms (counted in the inspection) and start. Returns the penalty. */
  function solveAfterInspection(inspectMs) {
    const { controller, finished } = makeTimer({ inspection: true })
    controller.press()
    controller.release() // the release of the press that started inspection does nothing
    expect(controller.state.phase).toBe(PHASE.INSPECTING)
    vi.advanceTimersByTime(inspectMs - HOLD_MS)
    controller.press()
    vi.advanceTimersByTime(HOLD_MS)
    expect(controller.state.phase).toBe(PHASE.READY)
    controller.release()
    vi.advanceTimersByTime(10_000)
    controller.otherKeyDown()
    return finished[0].penalty
  }

  it.each([
    [14_900, 'NONE'],
    [15_000, 'NONE'],
    [15_001, 'PLUS_TWO'],
    [16_900, 'PLUS_TWO'],
    [17_000, 'PLUS_TWO'],
    [17_100, 'DNF'],
  ])('starting after %i ms of inspection gives %s', (ms, penalty) => {
    expect(solveAfterInspection(ms)).toBe(penalty)
  })

  it('the penalty function has the same boundaries', () => {
    expect(inspectionPenalty(14_900)).toBe('NONE')
    expect(inspectionPenalty(15_000)).toBe('NONE')
    expect(inspectionPenalty(16_900)).toBe('PLUS_TWO')
    expect(inspectionPenalty(17_100)).toBe('DNF')
  })

  it('counts down from 15, then shows +2 and DNF, with cues at 8 s and 12 s', () => {
    expect(inspectionDisplay(0)).toBe('15')
    expect(inspectionDisplay(999)).toBe('15')
    expect(inspectionDisplay(1000)).toBe('14')
    expect(inspectionDisplay(14_999)).toBe('1')
    expect(inspectionDisplay(15_500)).toBe('+2')
    expect(inspectionDisplay(17_500)).toBe('DNF')
    expect(inspectionCue(7_999)).toBeNull()
    expect(inspectionCue(8_000)).toBe('8s!')
    expect(inspectionCue(12_000)).toBe('12s!')
    expect(inspectionCue(15_100)).toBeNull()
  })

  it('Escape cancels inspection and nothing is saved', () => {
    const { controller, finished } = makeTimer({ inspection: true })
    controller.press(); controller.release()
    vi.advanceTimersByTime(5_000)
    controller.cancel()
    expect(controller.state.phase).toBe(PHASE.IDLE)
    expect(controller.state.inspectionStart).toBeNull()
    expect(finished).toEqual([])
  })

  it('releasing a hold too early returns to inspection, which keeps counting', () => {
    const { controller } = makeTimer({ inspection: true })
    controller.press(); controller.release()
    vi.advanceTimersByTime(3_000)
    controller.press(); vi.advanceTimersByTime(100); controller.release()
    expect(controller.state.phase).toBe(PHASE.INSPECTING)
    expect(controller.elapsed()).toBe(3_100)
  })

  it('without inspection the timer behaves like the base machine', () => {
    const { controller } = makeTimer({ inspection: false })
    controller.press()
    expect(controller.state.phase).toBe(PHASE.HOLDING)
  })

  it('turning inspection on or off never changes a solve in progress', () => {
    const { controller } = makeTimer()
    controller.press(); vi.advanceTimersByTime(300); controller.release()
    controller.setInspection(true)
    expect(controller.state.inspectionEnabled).toBe(false)
  })
})

describe('abort for Time Attack', () => {
  it('discards a running solve without finishing it', () => {
    const { controller, finished } = makeTimer()
    controller.press()
    vi.advanceTimersByTime(HOLD_MS)
    controller.release()
    expect(controller.state.phase).toBe(PHASE.RUNNING)
    vi.advanceTimersByTime(5000)
    controller.abort()
    expect(controller.state.phase).toBe(PHASE.IDLE)
    expect(controller.state.result).toBeNull()
    expect(finished).toHaveLength(0)
  })

  it('does nothing when the timer is not running', () => {
    const { controller } = makeTimer()
    controller.abort()
    expect(controller.state.phase).toBe(PHASE.IDLE)
    controller.press()
    controller.abort()
    expect(controller.state.phase).toBe(PHASE.HOLDING)
  })

  it('keeps the inspection setting', () => {
    const { controller } = makeTimer({ inspection: true })
    controller.press()
    controller.release()
    controller.press()
    vi.advanceTimersByTime(HOLD_MS)
    controller.release()
    expect(controller.state.phase).toBe(PHASE.RUNNING)
    controller.abort()
    expect(controller.state.inspectionEnabled).toBe(true)
  })
})
