import { z } from 'zod'
import { codePoints, displayNameSchema } from '../users/schemas'

// The same rules the backend applies, so most mistakes are caught before a request. The backend still decides.

const utf8Bytes = (text: string) => new TextEncoder().encode(text).length

export const USERNAME_PATTERN = /^[A-Za-z0-9_]{3,15}$/

export const loginSchema = z.object({
  email: z.string().trim().min(1, 'Enter your email.'),
  password: z.string().min(1, 'Enter your password.'),
})

export const registerSchema = z.object({
  email: z
    .string()
    .trim()
    .max(254, 'Email must be at most 254 characters.')
    .pipe(z.email('Enter a valid email.')),
  username: z.string().regex(USERNAME_PATTERN, 'Use 3 to 15 letters, digits or underscores.'),
  displayName: displayNameSchema,
  password: z
    .string()
    .refine((password) => codePoints(password) >= 8, 'Password must be at least 8 characters.')
    .refine((password) => utf8Bytes(password) <= 72, 'Password is too long.'),
})

export type LoginForm = z.infer<typeof loginSchema>
export type RegisterForm = z.infer<typeof registerSchema>
