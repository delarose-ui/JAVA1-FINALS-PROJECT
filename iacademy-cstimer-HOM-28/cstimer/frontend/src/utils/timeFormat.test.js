import { describe, expect, it } from 'vitest'
import { formatSolve, formatStat, formatTime } from './timeFormat.js'

describe('formatTime', () => {
  it.each([
    [990, 2, '0.99'],
    [9500, 2, '9.50'],
    [59_999, 3, '59.999'],
    [59_999, 2, '59.99'], // truncated, never rounded up to 1:00.00
    [60_000, 2, '1:00.00'],
    [754_560, 2, '12:34.56'],
    [12_345, 3, '12.345'],
    [0, 2, '0.00'],
  ])('%i ms with %i decimals is %s', (ms, precision, text) => {
    expect(formatTime(ms, precision)).toBe(text)
  })

  it('shows "-" for a missing time', () => {
    expect(formatTime(null)).toBe('-')
  })
})

describe('formatSolve', () => {
  it('+2 shows the time with the penalty and a plus sign', () => {
    expect(formatSolve({ timeMs: 10_340, penalty: 'PLUS_TWO' })).toBe('12.34+')
  })

  it('DNF shows the raw time in brackets', () => {
    expect(formatSolve({ timeMs: 12_340, penalty: 'DNF' })).toBe('DNF(12.34)')
    expect(formatSolve({ timeMs: 12_345, penalty: 'DNF' }, 3)).toBe('DNF(12.345)')
  })

  it('a typed DNF without a time is just DNF', () => {
    expect(formatSolve({ timeMs: 1, penalty: 'DNF' })).toBe('DNF')
  })
})

describe('formatStat', () => {
  it('null is "-", a DNF is "DNF", a time is formatted', () => {
    expect(formatStat(null)).toBe('-')
    expect(formatStat({ timeMs: null, dnf: true })).toBe('DNF')
    expect(formatStat({ timeMs: 12_100, dnf: false })).toBe('12.10')
    expect(formatStat({ timeMs: 12_100, dnf: false }, 3)).toBe('12.100')
  })
})
