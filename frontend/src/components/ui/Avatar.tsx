import { initials } from './initials'

// Tailwind only ships classes it finds written in full, so the palette is listed instead of built from a hue
const COLORS = [
  'bg-sky-500',
  'bg-emerald-500',
  'bg-amber-500',
  'bg-rose-500',
  'bg-violet-500',
  'bg-teal-500',
  'bg-orange-500',
  'bg-indigo-500',
]

const SIZES = { md: 'size-10 text-sm', lg: 'size-12 text-base' }

/** A placeholder picture: the initials on a color that is always the same for the same username. */
export function Avatar({
  username,
  displayName,
  size = 'md',
}: {
  username: string
  displayName: string
  size?: keyof typeof SIZES
}) {
  return (
    <span
      aria-hidden="true"
      className={`inline-flex shrink-0 items-center justify-center rounded-full font-bold text-white ${SIZES[size]} ${COLORS[colorIndex(username)]}`}
    >
      {initials(displayName)}
    </span>
  )
}

function colorIndex(username: string): number {
  let hash = 0
  for (const char of username.toLowerCase()) {
    hash = (hash * 31 + char.codePointAt(0)!) >>> 0
  }
  return hash % COLORS.length
}
