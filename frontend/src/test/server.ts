import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'

export const CSRF_TOKEN = 'test-csrf-token'

export const ana = {
  id: '0193d2a0-0000-7000-8000-000000000001',
  email: 'ana@example.com',
  username: 'ana',
  displayName: 'Ana',
  bio: '',
}

/** The backend as the tests see it: no session, an empty timeline, no unread notifications and a CSRF endpoint that sets the cookie like Spring. */
export const server = setupServer(
  http.get('/api/auth/me', () =>
    HttpResponse.json({ detail: 'Authentication is required.' }, { status: 401 }),
  ),
  http.get('/api/auth/csrf', () => {
    document.cookie = `XSRF-TOKEN=${CSRF_TOKEN}; path=/`
    return new HttpResponse(null, { status: 204 })
  }),
  http.get('/api/timeline', () => HttpResponse.json({ items: [], nextCursor: null })),
  http.get('/api/notifications/unread-count', () => HttpResponse.json({ count: 0 })),
)

/** Makes GET /auth/me answer with the user, as if a session existed. */
export function signedInAs(user: typeof ana) {
  server.use(http.get('/api/auth/me', () => HttpResponse.json(user)))
}
