import { describe, expect, it } from 'vitest'
import { parseManualTime } from './parseManualTime.js'

describe('parseManualTime (HOM-35)', () => {
  it.each([
    ['12.34', 12_340],
    ['12.345', 12_345],
    ['12.3', 12_300],
    ['12.', 12_000],
    ['1:02.45', 62_450],
    ['1:02', 62_000],
    ['1234', 12_340],
    ['12345', 83_450], // 1:23.45
    ['5', 50],
    [' 9.87 ', 9_870],
  ])('"%s" is %i ms', (text, ms) => {
    expect(parseManualTime(text)).toEqual({ timeMs: ms, penalty: 'NONE' })
  })

  it('a trailing + is a +2 on that time', () => {
    expect(parseManualTime('12.34+')).toEqual({ timeMs: 12_340, penalty: 'PLUS_TWO' })
  })

  it('DNF, with or without a time, in any case', () => {
    expect(parseManualTime('DNF')).toEqual({ timeMs: 1, penalty: 'DNF' })
    expect(parseManualTime('dnf')).toEqual({ timeMs: 1, penalty: 'DNF' })
    expect(parseManualTime('DNF(12.34)')).toEqual({ timeMs: 12_340, penalty: 'DNF' })
  })

  it.each(['', 'abc', '12,34', '1:60.00', '0', '0.00', '-5', '1.2.3', '12.3456'])('rejects "%s" with a message', (text) => {
    expect(() => parseManualTime(text)).toThrow(/./)
  })
})
