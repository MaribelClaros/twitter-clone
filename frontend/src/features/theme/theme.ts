import { useSyncExternalStore } from 'react'

export type ThemePreference = 'system' | 'light' | 'dark'

/** Also read by public/theme.js, which applies the theme before the app loads. */
export const THEME_STORAGE_KEY = 'flock-theme'

const DARK_QUERY = '(prefers-color-scheme: dark)'
const listeners = new Set<() => void>()

/** The user's choice. Anything else in storage, or storage that cannot be read, means following the system. */
export function getThemePreference(): ThemePreference {
  let stored: string | null = null
  try {
    stored = localStorage.getItem(THEME_STORAGE_KEY)
  } catch {
    // Blocked storage, as in some private modes
  }
  return stored === 'light' || stored === 'dark' ? stored : 'system'
}

export function setThemePreference(preference: ThemePreference) {
  try {
    if (preference === 'system') {
      localStorage.removeItem(THEME_STORAGE_KEY)
    } else {
      localStorage.setItem(THEME_STORAGE_KEY, preference)
    }
  } catch {
    // The choice still applies to this page, it is only not remembered
  }
  applyTheme(preference)
  listeners.forEach((listener) => listener())
}

/** Sets the theme on <html>, where the colors in index.css switch on it. */
export function applyTheme(preference = getThemePreference()) {
  const dark =
    preference === 'dark' || (preference === 'system' && window.matchMedia(DARK_QUERY).matches)
  document.documentElement.dataset.theme = dark ? 'dark' : 'light'
}

function subscribe(listener: () => void) {
  listeners.add(listener)
  // While following the system, switching it to dark or light must reach the page too
  const media = window.matchMedia(DARK_QUERY)
  const onSystemChange = () => applyTheme()
  // A choice made in another tab arrives through storage
  const onStorage = (event: StorageEvent) => {
    if (event.key === THEME_STORAGE_KEY) {
      applyTheme()
      listener()
    }
  }
  media.addEventListener('change', onSystemChange)
  window.addEventListener('storage', onStorage)
  return () => {
    listeners.delete(listener)
    media.removeEventListener('change', onSystemChange)
    window.removeEventListener('storage', onStorage)
  }
}

/** The current choice, shared by every component that shows it. */
export function useThemePreference(): ThemePreference {
  return useSyncExternalStore(subscribe, getThemePreference)
}
