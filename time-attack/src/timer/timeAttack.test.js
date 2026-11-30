import { describe, expect, it } from 'vitest'
import {
  TIERS, clearsTier, fuseFraction, isExpired, isUnlocked, loadProgress, nextTier, remainingMs, saveProgress,
  tierLabel, withClear,
} from './timeAttack.js'

function fakeStorage(initial) {
  const data = new Map(initial === undefined ? [] : [['cstimer.timeAttack', initial]])
  return { getItem: (k) => data.get(k) ?? null, setItem: (k, v) => data.set(k, v) }
}

describe('time attack tiers', () => {
  it('goes from Sub-60 down to Sub-10 in steps of ten', () => {
    expect(TIERS).toEqual([60, 50, 40, 30, 20, 10])
    expect(tierLabel(50)).toBe('Sub-50')
  })

  it('counts down and never goes below zero', () => {
    expect(remainingMs(60, 0)).toBe(60_000)
    expect(remainingMs(60, 12_500)).toBe(47_500)
    expect(remainingMs(10, 99_000)).toBe(0)
  })

  it('expires exactly when the limit is reached', () => {
    expect(isExpired(10, 9_999)).toBe(false)
    expect(isExpired(10, 10_000)).toBe(true)
  })

  it('burns the fuse from 0 to 1', () => {
    expect(fuseFraction(40, 0)).toBe(0)
    expect(fuseFraction(40, 20_000)).toBe(0.5)
    expect(fuseFraction(40, 90_000)).toBe(1)
  })

  it('"sub" is strictly under the limit', () => {
    expect(clearsTier(30, { timeMs: 29_990, penalty: 'NONE' })).toBe(true)
    expect(clearsTier(30, { timeMs: 30_000, penalty: 'NONE' })).toBe(false)
  })

  it('counts a +2 penalty and never clears with a DNF', () => {
    expect(clearsTier(30, { timeMs: 28_500, penalty: 'PLUS_TWO' })).toBe(false)
    expect(clearsTier(30, { timeMs: 27_500, penalty: 'PLUS_TWO' })).toBe(true)
    expect(clearsTier(30, { timeMs: 5_000, penalty: 'DNF' })).toBe(false)
  })

  it('finds the next tier and stops after Sub-10', () => {
    expect(nextTier(60)).toBe(50)
    expect(nextTier(20)).toBe(10)
    expect(nextTier(10)).toBeNull()
  })

  it('unlocks a tier once the previous one is cleared', () => {
    expect(isUnlocked(60, [])).toBe(true)
    expect(isUnlocked(50, [])).toBe(false)
    expect(isUnlocked(50, [60])).toBe(true)
    expect(isUnlocked(30, [60, 50])).toBe(false)
  })

  it('clearing a tier selects the next one and keeps the last tier selected at Sub-10', () => {
    expect(withClear({ tier: 60, cleared: [] }, 60)).toEqual({ tier: 50, cleared: [60] })
    expect(withClear({ tier: 10, cleared: [60, 50, 40, 30, 20] }, 10)).toEqual({ tier: 10, cleared: [60, 50, 40, 30, 20, 10] })
    expect(withClear({ tier: 50, cleared: [60] }, 60)).toEqual({ tier: 50, cleared: [60] })
  })

  it('saves and loads progress, and ignores junk', () => {
    const storage = fakeStorage()
    saveProgress({ tier: 40, cleared: [60, 50] }, storage)
    expect(loadProgress(storage)).toEqual({ tier: 40, cleared: [60, 50] })
    expect(loadProgress(fakeStorage('not json'))).toEqual({ tier: 60, cleared: [] })
    expect(loadProgress(fakeStorage(JSON.stringify({ tier: 10, cleared: [] })))).toEqual({ tier: 60, cleared: [] })
  })
})
