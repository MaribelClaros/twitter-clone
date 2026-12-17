// The interface is in English, so dates are too. Only the time zone comes from the browser
const LOCALE = 'en-US'

const MINUTE = 60
const HOUR = 60 * MINUTE
const DAY = 24 * HOUR

/**
 * Short age of a tweet, as "now", "5m", "3h" or "6d", and then the date. Dates come in UTC and show in the
 * browser's time zone.
 */
export function shortAge(createdAt: string, now: Date = new Date()): string {
  const date = new Date(createdAt)
  const seconds = Math.max(0, Math.floor((now.getTime() - date.getTime()) / 1000))
  if (seconds < MINUTE) return 'now'
  if (seconds < HOUR) return `${Math.floor(seconds / MINUTE)}m`
  if (seconds < DAY) return `${Math.floor(seconds / HOUR)}h`
  if (seconds < 7 * DAY) return `${Math.floor(seconds / DAY)}d`
  return date.toLocaleDateString(LOCALE, {
    month: 'short',
    day: 'numeric',
    year: date.getFullYear() === now.getFullYear() ? undefined : 'numeric',
  })
}

/** The full date and time, for the tooltip and screen readers. */
export function fullDate(createdAt: string): string {
  return new Date(createdAt).toLocaleString(LOCALE, { dateStyle: 'medium', timeStyle: 'short' })
}

/** Month and year, as in "Joined May 2026". */
export function monthAndYear(date: string): string {
  return new Date(date).toLocaleDateString(LOCALE, { month: 'long', year: 'numeric' })
}
