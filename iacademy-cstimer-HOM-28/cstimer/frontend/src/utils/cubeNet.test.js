import { describe, expect, it } from 'vitest'
import { FACE_COLORS, faceletsToCells } from './cubeNet.js'

const SOLVED = 'UUUUUUUUURRRRRRRRRFFFFFFFFFDDDDDDDDDLLLLLLLLLBBBBBBBBB'

describe('cube net (HOM-21)', () => {
  it('turns 54 facelets into 54 colored cells', () => {
    const cells = faceletsToCells(SOLVED)
    expect(cells).toHaveLength(54)
    expect(new Set(cells.map((c) => `${c.x},${c.y}`)).size).toBe(54) // no two cells overlap
  })

  it('lays out the cross: U on top, L F R B across the middle, D below', () => {
    const cells = faceletsToCells(SOLVED)
    const at = (x, y) => cells.find((c) => c.x === x && c.y === y)
    expect(at(4, 1).color).toBe(FACE_COLORS.U) // centre of U
    expect(at(1, 4).color).toBe(FACE_COLORS.L)
    expect(at(4, 4).color).toBe(FACE_COLORS.F)
    expect(at(7, 4).color).toBe(FACE_COLORS.R)
    expect(at(10, 4).color).toBe(FACE_COLORS.B)
    expect(at(4, 7).color).toBe(FACE_COLORS.D)
    expect(at(0, 0)).toBeUndefined()
  })

  it('uses the standard colors and reads each face row by row', () => {
    // After R (the API's facelets for the scramble "R"): F's right column shows the D color (yellow).
    const afterR = 'UUFUUFUUFRRRRRRRRRFFDFFDFFDDDBDDBDDBLLLLLLLLLUBBUBBUBB'
    const cells = faceletsToCells(afterR)
    const f = cells.filter((c) => c.face === 'F')
    expect([f[2].color, f[5].color, f[8].color]).toEqual([FACE_COLORS.D, FACE_COLORS.D, FACE_COLORS.D])
    expect(FACE_COLORS).toMatchObject({ U: '#ffffff', D: '#ffd500', F: '#00a651' })
  })

  it('rejects anything that is not 54 facelet letters', () => {
    expect(() => faceletsToCells('UUU')).toThrow()
    expect(() => faceletsToCells(SOLVED.replace('U', 'X'))).toThrow()
    expect(() => faceletsToCells(null)).toThrow()
  })
})
