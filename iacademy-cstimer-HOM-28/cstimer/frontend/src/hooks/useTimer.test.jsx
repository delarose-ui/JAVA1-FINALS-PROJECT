// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { useRef } from 'react'
import { useTimer } from './useTimer.js'

function Harness({ onSolveFinished, enabled = true }) {
  const areaRef = useRef(null)
  const { phase } = useTimer({ enabled, onSolveFinished, areaRef })
  return (
    <div ref={areaRef} data-testid="area">
      <span data-testid="phase">{phase}</span>
      <input aria-label="comment" />
      <button type="button">a button</button>
    </div>
  )
}

const phase = () => screen.getByTestId('phase').textContent
const space = (type, target = window, extra = {}) => fireEvent[type](target, { code: 'Space', key: ' ', ...extra })

beforeEach(() => {
  vi.useFakeTimers()
  // The hook measures with performance.now(); tie it to the fake clock.
  vi.spyOn(performance, 'now').mockImplementation(() => Date.now())
})
afterEach(() => {
  cleanup()
  vi.restoreAllMocks()
  vi.useRealTimers()
})

describe('useTimer keyboard handling (HOM-22)', () => {
  it('runs a full solve with Space and reports it', () => {
    const finished = vi.fn()
    render(<Harness onSolveFinished={finished} />)
    space('keyDown')
    expect(phase()).toBe('HOLDING')
    act(() => vi.advanceTimersByTime(300))
    expect(phase()).toBe('READY')
    space('keyUp')
    expect(phase()).toBe('RUNNING')
    act(() => vi.advanceTimersByTime(4_321))
    fireEvent.keyDown(window, { key: 'a', code: 'KeyA' })
    expect(phase()).toBe('STOPPED')
    expect(finished).toHaveBeenCalledWith(expect.objectContaining({ timeMs: 4_321, penalty: 'NONE' }))
  })

  it('ignores Space typed in a text field', () => {
    render(<Harness onSolveFinished={vi.fn()} />)
    const input = screen.getByLabelText('comment')
    space('keyDown', input)
    act(() => vi.advanceTimersByTime(500))
    space('keyUp', input)
    expect(phase()).toBe('IDLE')
  })

  it('ignores auto-repeated keydown events while Space is held', () => {
    render(<Harness onSolveFinished={vi.fn()} />)
    space('keyDown')
    act(() => vi.advanceTimersByTime(200))
    space('keyDown', window, { repeat: true })
    act(() => vi.advanceTimersByTime(100))
    expect(phase()).toBe('READY')
  })

  it('prevents the default action of Space so a focused button is not clicked', () => {
    const click = vi.fn()
    render(<Harness onSolveFinished={vi.fn()} />)
    const button = screen.getByText('a button')
    button.addEventListener('click', click)
    button.focus()
    const notCancelled = fireEvent.keyDown(button, { code: 'Space', key: ' ' })
    expect(notCancelled).toBe(false)
    expect(document.activeElement).not.toBe(button)
  })

  it('does nothing while disabled (a dialog is open)', () => {
    render(<Harness onSolveFinished={vi.fn()} enabled={false} />)
    space('keyDown')
    expect(phase()).toBe('IDLE')
  })

  it('touching and holding the timer area works like Space', () => {
    const finished = vi.fn()
    render(<Harness onSolveFinished={finished} />)
    const area = screen.getByTestId('area')
    fireEvent.touchStart(area)
    act(() => vi.advanceTimersByTime(300))
    expect(phase()).toBe('READY')
    fireEvent.touchEnd(area)
    expect(phase()).toBe('RUNNING')
    act(() => vi.advanceTimersByTime(1_000))
    fireEvent.touchStart(area)
    expect(finished).toHaveBeenCalledWith(expect.objectContaining({ timeMs: 1_000 }))
  })
})
