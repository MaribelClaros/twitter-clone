import { MonitorIcon, MoonIcon, SunIcon } from '../../components/ui/icons'
import { setThemePreference, useThemePreference, type ThemePreference } from './theme'

const LABELS: Record<ThemePreference, string> = { system: 'System', light: 'Light', dark: 'Dark' }
const ICONS = { system: <MonitorIcon />, light: <SunIcon />, dark: <MoonIcon /> }
const NEXT: Record<ThemePreference, ThemePreference> = {
  system: 'light',
  light: 'dark',
  dark: 'system',
}

/** Shows the chosen theme and moves to the next one on each press: system, light, dark. */
export function ThemeButton({ className }: { className: string }) {
  const preference = useThemePreference()
  const next = NEXT[preference]

  return (
    <button
      type="button"
      onClick={() => setThemePreference(next)}
      className={className}
      aria-label={`Theme: ${LABELS[preference]}`}
      title={`Theme: ${LABELS[preference]}. Press for ${LABELS[next]}`}
    >
      {ICONS[preference]}
    </button>
  )
}
