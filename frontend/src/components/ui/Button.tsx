import type { ComponentProps } from 'react'

type ButtonProps = ComponentProps<'button'> & {
  variant?: 'primary' | 'secondary' | 'danger'
  size?: 'sm' | 'md'
}

const VARIANTS = {
  primary: 'bg-sky-700 text-white hover:bg-sky-800',
  secondary: 'border border-line-strong text-fg hover:bg-surface-strong',
  danger: 'bg-red-600 text-white hover:bg-red-700',
}

// Variants and sizes are props and not extra classes, because two classes for the same property (two paddings, two
// backgrounds) win by CSS order, not by the order they are written in
const SIZES = {
  sm: 'px-3 py-1 text-sm',
  md: 'px-4 py-2',
}

export function Button({
  variant = 'primary',
  size = 'md',
  className = '',
  type = 'button',
  ...props
}: ButtonProps) {
  return (
    <button
      type={type}
      className={`rounded-full font-semibold transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${VARIANTS[variant]} ${SIZES[size]} ${className}`}
      {...props}
    />
  )
}
