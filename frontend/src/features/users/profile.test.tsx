import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { makeProfile, makeTweet } from '../../test/fixtures'
import { renderApp } from '../../test/renderApp'
import { ana, server, signedInAs } from '../../test/server'

function serveProfile(profile = makeProfile(), tweets = [makeTweet()]) {
  server.use(
    http.get(`/api/users/${profile.username}`, () => HttpResponse.json(profile)),
    http.get(`/api/users/${profile.username}/tweets`, () =>
      HttpResponse.json({ items: tweets, nextCursor: null }),
    ),
  )
}

describe('profile', () => {
  it('shows the user and their tweets', async () => {
    signedInAs(ana)
    serveProfile(
      makeProfile({
        username: 'bob',
        displayName: 'Bob Stone',
        bio: 'Builds things',
        followersCount: 1,
        followingCount: 12,
        tweetsCount: 3,
      }),
      [
        makeTweet({
          content: 'Bob was here',
          author: { username: 'bob', displayName: 'Bob Stone' },
        }),
      ],
    )
    renderApp('/u/bob')

    const header = await screen.findByRole('region', { name: 'Profile' })
    expect(within(header).getByText('Bob Stone')).toBeInTheDocument()
    expect(within(header).getByText('@bob')).toBeInTheDocument()
    expect(within(header).getByText('Builds things')).toBeInTheDocument()
    expect(header).toHaveTextContent('12 Following')
    expect(header).toHaveTextContent('1 Follower')
    expect(screen.getByText('3 tweets')).toBeInTheDocument()
    expect(await screen.findByText('Bob was here')).toBeInTheDocument()
  })

  it('says when the account does not exist', async () => {
    signedInAs(ana)
    server.use(
      http.get('/api/users/ghost', () =>
        HttpResponse.json({ detail: 'User not found.' }, { status: 404 }),
      ),
    )
    renderApp('/u/ghost')

    expect(await screen.findByText('This account does not exist')).toBeInTheDocument()
  })

  it('offers to edit your own profile instead of following it', async () => {
    signedInAs(ana)
    const profile = makeProfile({ username: 'ana', displayName: 'Ana' })
    serveProfile(profile, [])
    // The URL keeps the case typed, and the backend matches usernames ignoring it
    server.use(http.get('/api/users/ANA', () => HttpResponse.json(profile)))
    renderApp('/u/ANA')

    expect(await screen.findByRole('link', { name: 'Edit profile' })).toHaveAttribute(
      'href',
      '/settings/profile',
    )
    expect(screen.queryByRole('button', { name: /Follow/ })).not.toBeInTheDocument()
    expect(await screen.findByText('@ana has not posted yet.')).toBeInTheDocument()
  })

  it('opens a profile from a tweet', async () => {
    signedInAs(ana)
    server.use(
      http.get('/api/timeline', () =>
        HttpResponse.json({
          items: [makeTweet({ author: { username: 'bob', displayName: 'Bob' } })],
          nextCursor: null,
        }),
      ),
    )
    serveProfile(makeProfile({ username: 'bob', bio: 'Hello from Bob' }))
    renderApp('/')

    await userEvent.click(await screen.findByRole('link', { name: 'Bob @bob' }))

    expect(await screen.findByText('Hello from Bob')).toBeInTheDocument()
  })
})

describe('follow', () => {
  it('follows at once and then shows the counts from the server', async () => {
    signedInAs(ana)
    let followed = false
    server.use(
      http.get('/api/users/bob', () =>
        HttpResponse.json(
          makeProfile({ followedByMe: followed, followersCount: followed ? 8 : 4 }),
        ),
      ),
      http.get('/api/users/bob/tweets', () => HttpResponse.json({ items: [], nextCursor: null })),
      http.put('/api/users/bob/follow', async () => {
        await delay(50)
        followed = true
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderApp('/u/bob')
    const header = await screen.findByRole('region', { name: 'Profile' })

    await userEvent.click(within(header).getByRole('button', { name: 'Follow @bob' }))

    expect(within(header).getByRole('button', { name: 'Follow @bob' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )
    expect(header).toHaveTextContent('5 Followers')
    // Others followed meanwhile, and the reloaded profile says so
    await waitFor(() => expect(header).toHaveTextContent('8 Followers'))
    expect(within(header).getByRole('button', { name: 'Follow @bob' })).toHaveTextContent(
      'Following',
    )
  })

  it('unfollows', async () => {
    signedInAs(ana)
    let followed = true
    server.use(
      http.get('/api/users/bob', () =>
        HttpResponse.json(
          makeProfile({ followedByMe: followed, followersCount: followed ? 1 : 0 }),
        ),
      ),
      http.get('/api/users/bob/tweets', () => HttpResponse.json({ items: [], nextCursor: null })),
      http.delete('/api/users/bob/follow', () => {
        followed = false
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderApp('/u/bob')

    await userEvent.click(await screen.findByRole('button', { name: 'Follow @bob' }))

    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Follow @bob' })).toHaveAttribute(
        'aria-pressed',
        'false',
      ),
    )
    expect(screen.getByRole('region', { name: 'Profile' })).toHaveTextContent('0 Followers')
  })

  it('goes back to how it was when the request fails', async () => {
    signedInAs(ana)
    serveProfile(makeProfile({ followersCount: 2 }), [])
    server.use(
      http.put('/api/users/bob/follow', async () => {
        await delay(50)
        return HttpResponse.json({ detail: 'Server error.' }, { status: 500 })
      }),
    )
    renderApp('/u/bob')
    const header = await screen.findByRole('region', { name: 'Profile' })

    await userEvent.click(within(header).getByRole('button', { name: 'Follow @bob' }))
    expect(header).toHaveTextContent('3 Followers')

    await waitFor(() =>
      expect(within(header).getByRole('button', { name: 'Follow @bob' })).toHaveAttribute(
        'aria-pressed',
        'false',
      ),
    )
    expect(header).toHaveTextContent('2 Followers')
  })
})

describe('edit profile', () => {
  it('saves the changes and shows them on the profile and the sidebar', async () => {
    signedInAs(ana)
    let sent: unknown
    let saved = makeProfile({ username: 'ana', displayName: 'Ana' })
    server.use(
      http.get('/api/users/ana', () => HttpResponse.json(saved)),
      http.get('/api/users/ana/tweets', () => HttpResponse.json({ items: [], nextCursor: null })),
      http.patch('/api/users/ana', async ({ request }) => {
        sent = await request.json()
        saved = { ...saved, displayName: 'Ana B', bio: 'Hi there' }
        return HttpResponse.json(saved)
      }),
    )
    const { router } = renderApp('/settings/profile')

    const name = await screen.findByRole('textbox', { name: 'Display name' })
    expect(screen.getByRole('button', { name: 'Save' })).toBeDisabled()
    await userEvent.clear(name)
    await userEvent.type(name, '  Ana B ')
    await userEvent.type(screen.getByRole('textbox', { name: 'Bio' }), 'Hi there')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    await waitFor(() => expect(router.state.location.pathname).toBe('/u/ana'))
    expect(sent).toEqual({ displayName: 'Ana B', bio: 'Hi there' })
    const header = await screen.findByRole('region', { name: 'Profile' })
    expect(within(header).getByText('Hi there')).toBeInTheDocument()
    expect(screen.getByRole('complementary', { name: 'Sidebar' })).toHaveTextContent('Ana B')
  })

  it('checks the limits before sending and counts the bio like the backend', async () => {
    signedInAs(ana)
    renderApp('/settings/profile')

    const bio = await screen.findByRole('textbox', { name: 'Bio' })
    await userEvent.type(bio, '😀😀')
    expect(screen.getByText('158 characters left')).toBeInTheDocument()

    await userEvent.clear(screen.getByRole('textbox', { name: 'Display name' }))
    await userEvent.type(screen.getByRole('textbox', { name: 'Display name' }), '   ')
    await userEvent.click(bio)
    await userEvent.paste('a'.repeat(160))
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByText('Enter a display name.')).toBeInTheDocument()
    expect(screen.getByText('Bio must be at most 160 characters.')).toBeInTheDocument()
  })

  it('shows field errors from the server under the field', async () => {
    signedInAs(ana)
    server.use(
      http.patch('/api/users/ana', () =>
        HttpResponse.json(
          {
            detail: 'Invalid request.',
            errors: [{ field: 'bio', message: 'must be at most 160 characters' }],
          },
          { status: 400 },
        ),
      ),
    )
    renderApp('/settings/profile')

    await userEvent.type(await screen.findByRole('textbox', { name: 'Bio' }), 'Hi')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByText('Bio must be at most 160 characters.')).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })
})
