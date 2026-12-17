/** One invalid field, as the backend lists them in a 400 or 409 response. */
export type FieldError = { field: string; message: string }

/** A failed request, carrying the backend's ProblemDetail (RFC 9457) when there is one. */
export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: FieldError[]

  constructor(status: number, detail: string, fieldErrors: FieldError[] = []) {
    super(detail)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'
const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS'])

type RequestOptions = {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  signal?: AbortSignal
}

/**
 * The only way the app talks to the backend. Sends the session cookie, adds the CSRF token to every request that
 * changes state and turns error responses into {@link ApiError}. Returns undefined for 204 responses.
 */
export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const method = options.method ?? 'GET'
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }
  if (!SAFE_METHODS.has(method)) {
    headers[CSRF_HEADER] = await csrfToken()
  }

  const response = await fetch(`/api${path}`, {
    method,
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
    // The frontend is always served from the same origin as the API, so the cookie never goes to another site
    credentials: 'same-origin',
    signal: options.signal,
  })

  if (!response.ok) {
    throw await toApiError(response)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

// The backend sets the token cookie on login, logout and GET /auth/csrf. A first visit has none yet, so it asks for it.
async function csrfToken(): Promise<string> {
  const existing = readCookie(CSRF_COOKIE)
  if (existing) {
    return existing
  }
  const response = await fetch('/api/auth/csrf', { credentials: 'same-origin' })
  if (!response.ok) {
    throw await toApiError(response)
  }
  const token = readCookie(CSRF_COOKIE)
  if (!token) {
    throw new ApiError(response.status, 'Could not get a CSRF token.')
  }
  return token
}

function readCookie(name: string): string | undefined {
  const prefix = `${name}=`
  const cookie = document.cookie.split('; ').find((entry) => entry.startsWith(prefix))
  return cookie === undefined ? undefined : decodeURIComponent(cookie.slice(prefix.length))
}

async function toApiError(response: Response): Promise<ApiError> {
  const fallback = `Request failed with status ${response.status}.`
  try {
    const problem = (await response.json()) as { detail?: string; errors?: FieldError[] }
    return new ApiError(response.status, problem.detail ?? fallback, problem.errors ?? [])
  } catch {
    // Not JSON, for example a proxy error page
    return new ApiError(response.status, fallback)
  }
}
