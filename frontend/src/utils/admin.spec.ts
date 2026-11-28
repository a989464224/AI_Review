import { describe, expect, it } from 'vitest'
import { isAdminUser } from './admin'

describe('isAdminUser', () => {
  it('returns true for admin role', () => {
    expect(isAdminUser(['ROLE_ADMIN', 'ROLE_USER'])).toBe(true)
  })

  it('returns false for a normal user', () => {
    expect(isAdminUser(['ROLE_USER'])).toBe(false)
  })

  it('returns false for empty or missing roles', () => {
    expect(isAdminUser([])).toBe(false)
    expect(isAdminUser(undefined)).toBe(false)
    expect(isAdminUser(null)).toBe(false)
  })
})
