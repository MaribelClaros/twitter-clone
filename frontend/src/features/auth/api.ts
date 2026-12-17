import { api, ApiError } from '../../api/client'

/** The signed-in user's own account. Only this endpoint returns an email. */
export type CurrentUser = {
  id: string
  email: string
  username: string
  displayName: string
  bio: string
}

export type LoginInput = { email: string; password: string }

export type RegisterInput = {
  email: string
  username: string
  displayName: string
  password: string
}

/** The signed-in user, or null when there is no session. */
export async function fetchCurrentUser(): Promise<CurrentUser | null> {
  try {
    return await api<CurrentUser>('/auth/me')
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return null
    }
    throw error
  }
}

export function login(input: LoginInput): Promise<CurrentUser> {
  return api<CurrentUser>('/auth/login', { method: 'POST', body: input })
}

/** Creates the account and starts its session in one step. */
export function register(input: RegisterInput): Promise<CurrentUser> {
  return api<CurrentUser>('/auth/register', { method: 'POST', body: input })
}

export function logout(): Promise<void> {
  return api<void>('/auth/logout', { method: 'POST' })
}
