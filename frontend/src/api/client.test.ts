import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { CSRF_TOKEN, server } from '../test/server'
import { api, ApiError } from './client'

describe('api', () => {
  it('reads JSON without asking for a CSRF token on GET', async () => {
    let csrfRequested = false
    let csrfHeader: string | null = 'not read'
    server.use(
      http.get('/api/auth/csrf', () => {
        csrfRequested = true
        return new HttpResponse(null, { status: 204 })
      }),
      http.get('/api/things', ({ request }) => {
        csrfHeader = request.headers.get('X-XSRF-TOKEN')
        return HttpResponse.json({ name: 'thing' })
      }),
    )

    await expect(api('/things')).resolves.toEqual({ name: 'thing' })
    expect(csrfHeader).toBeNull()
    expect(csrfRequested).toBe(false)
  })

  it('gets a CSRF token first when there is none and sends it on writes', async () => {
    let csrfHeader: string | null = null
    let body: unknown
    server.use(
      http.post('/api/things', async ({ request }) => {
        csrfHeader = request.headers.get('X-XSRF-TOKEN')
        body = await request.json()
        return HttpResponse.json({ id: 1 }, { status: 201 })
      }),
    )

    await expect(api('/things', { method: 'POST', body: { name: 'thing' } })).resolves.toEqual({
      id: 1,
    })
    expect(csrfHeader).toBe(CSRF_TOKEN)
    expect(body).toEqual({ name: 'thing' })
  })

  it('reuses the token already in the cookie', async () => {
    document.cookie = 'XSRF-TOKEN=from-cookie; path=/'
    let csrfHeader: string | null = null
    server.use(
      http.get('/api/auth/csrf', () => HttpResponse.error()),
      http.delete('/api/things/1', ({ request }) => {
        csrfHeader = request.headers.get('X-XSRF-TOKEN')
        return new HttpResponse(null, { status: 204 })
      }),
    )

    await expect(api('/things/1', { method: 'DELETE' })).resolves.toBeUndefined()
    expect(csrfHeader).toBe('from-cookie')
  })

  it('turns a ProblemDetail into an ApiError with its field errors', async () => {
    server.use(
      http.get('/api/things', () =>
        HttpResponse.json(
          {
            detail: 'The request has invalid fields.',
            errors: [{ field: 'size', message: 'is invalid' }],
          },
          { status: 400 },
        ),
      ),
    )

    const error = await api('/things').catch((caught: unknown) => caught)

    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({
      status: 400,
      message: 'The request has invalid fields.',
      fieldErrors: [{ field: 'size', message: 'is invalid' }],
    })
  })

  it('still fails clearly when the error is not JSON', async () => {
    server.use(http.get('/api/things', () => new HttpResponse('Bad Gateway', { status: 502 })))

    await expect(api('/things')).rejects.toMatchObject({
      status: 502,
      message: 'Request failed with status 502.',
    })
  })
})
