import { describe, expect, it } from 'vitest'
import { monthAndYear, shortAge } from './time'

const NOW = new Date('2026-12-17T12:00:00Z')

describe('shortAge', () => {
  it.each([
    ['2026-12-17T11:59:30Z', 'now'],
    ['2026-12-17T11:55:00Z', '5m'],
    ['2026-12-17T09:00:00Z', '3h'],
    ['2026-12-11T12:00:00Z', '6d'],
    // A clock slightly ahead on the server never shows a negative age
    ['2026-12-17T12:00:05Z', 'now'],
  ])('shows %s as %s', (createdAt, expected) => {
    expect(shortAge(createdAt, NOW)).toBe(expected)
  })

  it('shows the date after a week, with the year only when it is not this one', () => {
    expect(shortAge('2026-12-01T12:00:00Z', NOW)).toMatch(/Dec/)
    expect(shortAge('2026-12-01T12:00:00Z', NOW)).not.toMatch(/2026/)
    expect(shortAge('2025-06-01T12:00:00Z', NOW)).toMatch(/2025/)
  })

  it('always uses English month names', () => {
    expect(monthAndYear('2026-05-15T12:00:00Z')).toBe('May 2026')
  })
})
