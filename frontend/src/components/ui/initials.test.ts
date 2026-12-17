import { describe, expect, it } from 'vitest'
import { initials } from './initials'

describe('initials', () => {
  it.each([
    ['Ana', 'A'],
    ['ana maría lópez', 'AL'],
    ['  Bob   Smith  ', 'BS'],
    ['😀 Party', '😀P'],
    ['Élodie', 'É'],
    ['', '?'],
  ])('turns %j into %j', (name, expected) => {
    expect(initials(name)).toBe(expected)
  })
})
