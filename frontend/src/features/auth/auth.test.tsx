import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { ana, CSRF_TOKEN, server, signedInAs } from '../../test/server'
import { renderApp } from '../../test/renderApp'

describe('login', () => {
  it('sends a visitor without a session to login', async () => {
    const { router } = renderApp('/')

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/login')
  })

  it('checks the fields before sending anything', async () => {
    let requested = false
    server.use(http.post('/api/auth/login', () => ((requested = true), HttpResponse.json(ana))))
    renderApp('/login')

    await userEvent.click(await screen.findByRole('button', { name: 'Log in' }))

    expect(await screen.findByText('Enter your email.')).toBeInTheDocument()
    expect(screen.getByText('Enter your password.')).toBeInTheDocument()
    expect(screen.getByLabelText('Email')).toHaveAttribute('aria-invalid', 'true')
    expect(requested).toBe(false)
  })

  it('shows the server message for wrong credentials', async () => {
    server.use(
      http.post('/api/auth/login', () =>
        HttpResponse.json({ detail: 'Invalid email or password.' }, { status: 401 }),
      ),
    )
    renderApp('/login')

    await logIn('ana@example.com', 'wrong-password')

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password.')
  })

  it('logs in with the CSRF token and returns to the page that asked for it', async () => {
    let request: { body: unknown; csrf: string | null } | undefined
    server.use(
      http.post('/api/auth/login', async ({ request: sent }) => {
        request = { body: await sent.json(), csrf: sent.headers.get('X-XSRF-TOKEN') }
        signedInAs(ana)
        return HttpResponse.json(ana)
      }),
    )
    const { router } = renderApp({ pathname: '/login', state: { from: '/?tab=latest' } })

    await logIn('  ana@example.com ', 'correct-horse')

    expect(await screen.findByText('@ana')).toBeInTheDocument()
    expect(router.state.location.pathname + router.state.location.search).toBe('/?tab=latest')
    expect(request).toEqual({
      body: { email: 'ana@example.com', password: 'correct-horse' },
      csrf: CSRF_TOKEN,
    })
  })

  it.each(['//evil.example', '/\\evil.example', 'https://evil.example'])(
    'never returns to another site after login, such as %s',
    async (from) => {
      server.use(http.post('/api/auth/login', () => HttpResponse.json(ana)))
      const { router } = renderApp({ pathname: '/login', state: { from } })

      await logIn('ana@example.com', 'correct-horse')

      await waitFor(() => expect(router.state.location.pathname).toBe('/'))
    },
  )

  it('sends a signed-in user away from login', async () => {
    signedInAs(ana)
    const { router } = renderApp('/login')

    expect(await screen.findByText('@ana')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/')
  })
})

describe('register', () => {
  it('checks the same rules as the backend', async () => {
    renderApp('/register')

    await userEvent.type(await screen.findByLabelText('Email'), 'not-an-email')
    await userEvent.type(screen.getByLabelText('Username'), 'ana!')
    await userEvent.type(screen.getByLabelText('Display name'), '   ')
    await userEvent.type(screen.getByLabelText('Password'), 'short')
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }))

    expect(await screen.findByText('Enter a valid email.')).toBeInTheDocument()
    expect(screen.getByText('Use 3 to 15 letters, digits or underscores.')).toBeInTheDocument()
    expect(screen.getByText('Enter a display name.')).toBeInTheDocument()
    expect(screen.getByText('Password must be at least 8 characters.')).toBeInTheDocument()
  })

  it('shows a taken username under its field', async () => {
    server.use(
      http.post('/api/auth/register', () =>
        HttpResponse.json(
          {
            detail: 'username is already taken',
            errors: [{ field: 'username', message: 'is already taken' }],
          },
          { status: 409 },
        ),
      ),
    )
    renderApp('/register')

    await fillRegistration()

    expect(await screen.findByText('Username is already taken.')).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('creates the account and goes home signed in', async () => {
    server.use(
      http.post('/api/auth/register', () => {
        signedInAs(ana)
        return HttpResponse.json(ana, { status: 201 })
      }),
    )
    renderApp('/register')

    await fillRegistration()

    expect(await screen.findByText('@ana')).toBeInTheDocument()
  })
})

describe('session', () => {
  it('logs out and goes back to login', async () => {
    signedInAs(ana)
    server.use(
      http.post('/api/auth/logout', () => {
        server.use(
          http.get('/api/auth/me', () =>
            HttpResponse.json({ detail: 'Authentication is required.' }, { status: 401 }),
          ),
        )
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const { router } = renderApp('/')

    // The sidebar and the bottom bar both have one, and CSS shows only one of them
    const [logoutButton] = await screen.findAllByRole('button', { name: 'Log out' })
    await userEvent.click(logoutButton!)

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/login')
  })

  it('goes to login when any request finds the session ended', async () => {
    signedInAs(ana)
    server.use(
      http.get('/api/anything', () =>
        HttpResponse.json({ detail: 'Authentication is required.' }, { status: 401 }),
      ),
    )
    const { queryClient, router } = renderApp('/')
    await screen.findByText('@ana')

    await queryClient
      .fetchQuery({
        queryKey: ['anything'],
        queryFn: () => import('../../api/client').then(({ api }) => api('/anything')),
      })
      .catch(() => undefined)

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/login')
  })
})

async function logIn(email: string, password: string) {
  await userEvent.type(await screen.findByLabelText('Email'), email)
  await userEvent.type(screen.getByLabelText('Password'), password)
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
}

async function fillRegistration() {
  await userEvent.type(await screen.findByLabelText('Email'), 'ana@example.com')
  await userEvent.type(screen.getByLabelText('Username'), 'ana')
  await userEvent.type(screen.getByLabelText('Display name'), 'Ana')
  await userEvent.type(screen.getByLabelText('Password'), 'correct-horse')
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
}
