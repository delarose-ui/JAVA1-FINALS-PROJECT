import { describe, expect, it } from 'vitest'
import { backoffMs, classifyError, isSameSolve, loadQueue, newQueueItem, saveQueue } from './solveQueue.js'

function memoryStorage() {
  const data = {}
  return {
    getItem: (k) => (k in data ? data[k] : null),
    setItem: (k, v) => { data[k] = String(v) },
    removeItem: (k) => { delete data[k] },
    data,
  }
}

describe('retry queue rules (HOM-46)', () => {
  it('backs off 2, 4, 8 ... seconds up to a minute', () => {
    expect([1, 2, 3, 4, 5, 6, 7, 10].map(backoffMs)).toEqual([2000, 4000, 8000, 16000, 32000, 60000, 60000, 60000])
  })

  it('retries network and server errors, never validation errors', () => {
    expect(classifyError({ status: 0 })).toBe('retry')
    expect(classifyError({ status: 503 })).toBe('retry')
    expect(classifyError({ status: 400 })).toBe('reject')
    expect(classifyError({ status: 404 })).toBe('reject')
    expect(classifyError({ status: 401 })).toBe('auth')
    expect(classifyError(new Error('boom'))).toBe('retry')
  })

  it('recognises a solve the server already has, so a retry never duplicates it', () => {
    const body = { timeMs: 12_345, scramble: 'R U ', solvedAt: '2026-11-30T08:00:00.123Z', penalty: 'NONE' }
    expect(isSameSolve({ timeMs: 12_345, scramble: 'R U', solvedAt: '2026-11-30T08:00:00.123Z' }, body)).toBe(true)
    expect(isSameSolve({ timeMs: 12_346, scramble: 'R U', solvedAt: '2026-11-30T08:00:00.123Z' }, body)).toBe(false)
    expect(isSameSolve({ timeMs: 12_345, scramble: 'R U', solvedAt: '2026-11-30T08:00:01.123Z' }, body)).toBe(false)
  })

  it('survives a reload: the queue is stored and read back in order', () => {
    const storage = memoryStorage()
    const a = newQueueItem(1, { timeMs: 1 })
    const b = newQueueItem(1, { timeMs: 2 })
    saveQueue('q', [a, b], storage)
    expect(loadQueue('q', storage).map((i) => i.body.timeMs)).toEqual([1, 2])
    expect(a.clientId).not.toBe(b.clientId)
    saveQueue('q', [], storage)
    expect(storage.data).toEqual({})
  })

  it('a corrupt stored queue reads as empty', () => {
    const storage = memoryStorage()
    storage.setItem('q', '{not json')
    expect(loadQueue('q', storage)).toEqual([])
  })
})
