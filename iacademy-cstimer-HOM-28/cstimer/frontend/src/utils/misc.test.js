import { describe, expect, it } from 'vitest'
import { countCsvRows, previewImport } from './importPreview.js'
import { buildChart, linePath } from './trendChart.js'
import { isTypingTarget } from './typingTarget.js'
import { fileNameFrom } from '../api/timer.js'
import { tokenUserId } from './tokenStorage.js'

describe('import preview (HOM-38)', () => {
  it('counts CSV rows, with line breaks inside quoted comments', () => {
    const csv = 'solve_no,time_ms,penalty,effective_time_ms,scramble,comment,solved_at\r\n1,1000,NONE,1000,R,"a\nb",x\r\n2,2000,NONE,2000,R,,x\r\n\r\n'
    expect(countCsvRows(csv)).toBe(3)
    expect(previewImport('s.csv', '﻿' + csv)).toEqual({ count: 2, format: 'csv' })
  })

  it('counts JSON solves in the export shape or a plain array', () => {
    expect(previewImport('s.json', '{"session":"x","solves":[{},{},{}]}')).toEqual({ count: 3, format: 'json' })
    expect(previewImport('s.txt', '[{}]')).toEqual({ count: 1, format: 'json' })
  })

  it('explains files that cannot be imported', () => {
    expect(() => previewImport('s.csv', '')).toThrow('empty')
    expect(() => previewImport('s.csv', 'a,b\n1,2')).toThrow('time_ms')
    expect(() => previewImport('s.json', '{oops')).toThrow('JSON')
    expect(() => previewImport('s.json', '{"solves":3}')).toThrow('solves')
  })
})

describe('trend chart (HOM-36)', () => {
  const t = (ms) => ({ timeMs: ms, dnf: false })
  const DNF = { timeMs: null, dnf: true }
  it('leaves gaps for DNFs and missing windows', () => {
    expect(linePath([1, null, 3, 4], (i) => i, (v) => v)).toBe('M0.0,1.0M2.0,3.0L3.0,4.0')
  })

  it('maps solves to x, marks DNFs and finds the solve under the mouse', () => {
    const trend = { solveIds: [1, 2, 3], times: [t(10_000), DNF, t(12_000)], mo3: [null, null, DNF], ao100: [null, null, null] }
    const chart = buildChart(trend, 200, 100, { left: 0, right: 0, top: 0, bottom: 0 })
    expect(chart.n).toBe(3)
    expect(chart.dnfIndexes).toEqual([1])
    expect(chart.indexAt(0)).toBe(0)
    expect(chart.indexAt(110)).toBe(1)
    expect(chart.indexAt(999)).toBe(2)
    expect(chart.mo3Path).toBe('')
    expect(chart.timesPath.startsWith('M0.0,')).toBe(true)
  })

  it('handles 1,000 solves quickly', () => {
    const times = Array.from({ length: 1000 }, (_, i) => t(10_000 + (i % 37) * 100))
    const trend = { solveIds: times.map((_, i) => i), times, mo3: times, ao100: times }
    const start = performance.now()
    const chart = buildChart(trend, 760, 320)
    expect(chart.timesPath.split('L')).toHaveLength(1000)
    expect(performance.now() - start).toBeLessThan(200)
  })
})

describe('keys typed in text fields are not timer keys', () => {
  it.each([
    [{ tagName: 'INPUT', type: 'text' }, true],
    [{ tagName: 'INPUT', type: 'email' }, true],
    [{ tagName: 'TEXTAREA' }, true],
    [{ tagName: 'SELECT' }, true],
    [{ tagName: 'DIV', isContentEditable: true }, true],
    [{ tagName: 'INPUT', type: 'checkbox' }, false],
    [{ tagName: 'BUTTON' }, false],
    [{ tagName: 'BODY' }, false],
    [null, false],
  ])('%o -> %s', (target, expected) => {
    expect(isTypingTarget(target)).toBe(expected)
  })
})

describe('small helpers', () => {
  it('reads the export file name from Content-Disposition', () => {
    expect(fileNameFrom('attachment; filename="cstimer-Session_1.csv"')).toBe('cstimer-Session_1.csv')
    expect(fileNameFrom("attachment; filename=\"x.csv\"; filename*=UTF-8''cstimer-%C3%A9.csv")).toBe('cstimer-é.csv')
    expect(fileNameFrom('')).toBeNull()
  })

  it('reads the user id from a token without verifying it', () => {
    const payload = btoa(JSON.stringify({ sub: 'a@b.c', uid: 7 })).replace(/=+$/, '')
    expect(tokenUserId(`h.${payload}.s`)).toBe(7)
    expect(tokenUserId('garbage')).toBeNull()
    expect(tokenUserId(null)).toBeNull()
  })
})
