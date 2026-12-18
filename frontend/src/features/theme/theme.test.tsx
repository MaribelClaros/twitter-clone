import { act, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { FakeMediaQueries } from '../../test/fakeMatchMedia'
import { renderApp } from '../../test/renderApp'
// The script index.html loads before the app, as text, to run it the way the browser does
import themeScript from '../../../public/theme.js?raw'
import { ana, signedInAs } from '../../test/server'
import { THEME_STORAGE_KEY } from './theme'

const runThemeScript = () => new Function(themeScript)()

const theme = () => document.documentElement.dataset.theme

async function sidebarThemeButton() {
  const sidebar = await screen.findByRole('complementary', { name: 'Sidebar' })
  return within(sidebar).getByRole('button', { name: /^Theme:/ })
}

describe('theme before the app loads', () => {
  afterEach(() => vi.restoreAllMocks())

  it('follows the system when nothing was chosen', () => {
    FakeMediaQueries.setSystemDark(true)
    runThemeScript()
    expect(theme()).toBe('dark')

    FakeMediaQueries.setSystemDark(false)
    runThemeScript()
    expect(theme()).toBe('light')
  })

  it('applies the saved choice over the system', () => {
    FakeMediaQueries.setSystemDark(true)
    localStorage.setItem(THEME_STORAGE_KEY, 'light')
    runThemeScript()
    expect(theme()).toBe('light')

    FakeMediaQueries.setSystemDark(false)
    localStorage.setItem(THEME_STORAGE_KEY, 'dark')
    runThemeScript()
    expect(theme()).toBe('dark')
  })

  it('follows the system when storage is blocked', () => {
    FakeMediaQueries.setSystemDark(true)
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('Blocked', 'SecurityError')
    })
    runThemeScript()
    expect(theme()).toBe('dark')
  })
})

describe('theme button', () => {
  it('moves through system, light and dark, and remembers the choice', async () => {
    signedInAs(ana)
    FakeMediaQueries.setSystemDark(true)
    renderApp('/')
    const button = await sidebarThemeButton()
    expect(button).toHaveAccessibleName('Theme: System')

    await userEvent.click(button)
    expect(button).toHaveAccessibleName('Theme: Light')
    expect(theme()).toBe('light')
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('light')

    await userEvent.click(button)
    expect(button).toHaveAccessibleName('Theme: Dark')
    expect(theme()).toBe('dark')
    // The phone navigation shows the same choice
    const bottomNav = screen.getAllByRole('navigation', { name: 'Main' }).at(-1)!
    expect(within(bottomNav).getByRole('button', { name: 'Theme: Dark' })).toBeInTheDocument()

    await userEvent.click(button)
    expect(button).toHaveAccessibleName('Theme: System')
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBeNull()
    expect(theme()).toBe('dark')
  })

  it('follows a system change only while set to system', async () => {
    signedInAs(ana)
    renderApp('/')
    const button = await sidebarThemeButton()

    act(() => FakeMediaQueries.setSystemDark(true))
    expect(theme()).toBe('dark')

    await userEvent.click(button)
    expect(theme()).toBe('light')
    act(() => FakeMediaQueries.setSystemDark(false))
    act(() => FakeMediaQueries.setSystemDark(true))
    expect(theme()).toBe('light')
  })

  it('takes a choice made in another tab', async () => {
    signedInAs(ana)
    renderApp('/')
    const button = await sidebarThemeButton()

    act(() => {
      localStorage.setItem(THEME_STORAGE_KEY, 'dark')
      window.dispatchEvent(new StorageEvent('storage', { key: THEME_STORAGE_KEY }))
    })

    expect(button).toHaveAccessibleName('Theme: Dark')
    expect(theme()).toBe('dark')
  })
})
