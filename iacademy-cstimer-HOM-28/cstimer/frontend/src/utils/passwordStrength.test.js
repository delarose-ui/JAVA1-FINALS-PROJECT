import { describe, expect, it } from 'vitest'
import { evaluatePassword, passwordRequirementError } from './passwordStrength.js'
import { validateRegister } from './validation.js'

describe('evaluatePassword', () => {
  it('returns an empty result for no input', () => {
    expect(evaluatePassword('').empty).toBe(true)
  })
  it('rates short single-type passwords very weak and tells the user what to add', () => {
    const r = evaluatePassword('abc')
    expect(r.level).toBe(0)
    expect(r.meetsRequirements).toBe(false)
    expect(r.tips.join(' ')).toMatch(/uppercase/)
    expect(r.tips.join(' ')).toMatch(/symbol/)
  })
  it('accepts but does not max-rate a short password that meets the rules', () => {
    const r = evaluatePassword('Abcdef1!')
    expect(r.meetsRequirements).toBe(true)
    expect(r.level).toBeLessThan(4)
    expect(r.tips.join(' ')).toMatch(/Longer/)
  })
  it('rates a long mixed password Strong with no advice', () => {
    const r = evaluatePassword('Tr0ub4dor&Sunflower9!')
    expect(r.label).toBe('Strong')
    expect(r.tips).toEqual([])
  })
  it('flags common patterns', () => {
    expect(evaluatePassword('Password123!').tips.join(' ')).toMatch(/common/)
  })
})

describe('validateRegister password rules', () => {
  const base = { firstName: 'A', lastName: 'B', email: 'a@b.co', confirmPassword: '' }
  it('rejects weak passwords with advice', () => {
    const errors = validateRegister({ ...base, password: 'abcde', confirmPassword: 'abcde' })
    expect(errors.password).toMatch(/too weak/)
  })
  it('accepts a password that meets every rule', () => {
    expect(passwordRequirementError('Classroom123!')).toBeNull()
    expect(validateRegister({ ...base, password: 'Classroom123!', confirmPassword: 'Classroom123!' })).toEqual({})
  })
})
