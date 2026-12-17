import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { makeProfile, makeUser } from '../../test/fixtures'
import { renderApp } from '../../test/renderApp'
import { ana, server, signedInAs } from '../../test/server'

const bob = makeProfile({
  username: 'bob',
  displayName: 'Bob Stone',
  followersCount: 2,
  followingCount: 1,
})

function serveBob() {
  server.use(
    http.get('/api/users/bob', () => HttpResponse.json(bob)),
    http.get('/api/users/bob/tweets', () => HttpResponse.json({ items: [], nextCursor: null })),
  )
}

describe('followers and following', () => {
  it('opens from the profile counts and switches between the two lists', async () => {
    signedInAs(ana)
    serveBob()
    server.use(
      http.get('/api/users/bob/followers', () =>
        HttpResponse.json({
          items: [makeUser('carl', { bio: 'Plays chess' }), makeUser('dana')],
          nextCursor: null,
        }),
      ),
      http.get('/api/users/bob/following', () =>
        HttpResponse.json({ items: [makeUser('erin')], nextCursor: null }),
      ),
    )
    const { router } = renderApp('/u/bob')

    await userEvent.click(await screen.findByRole('link', { name: '2 Followers' }))

    const followers = await screen.findByRole('list', { name: 'Followers' })
    expect(router.state.location.pathname).toBe('/u/bob/followers')
    expect(within(followers).getByRole('link', { name: 'CARL @carl' })).toHaveAttribute(
      'href',
      '/u/carl',
    )
    expect(within(followers).getByText('Plays chess')).toBeInTheDocument()
    expect(within(followers).getAllByRole('listitem')).toHaveLength(2)
    expect(screen.getByRole('link', { name: 'Followers' })).toHaveAttribute('aria-current', 'page')

    await userEvent.click(screen.getByRole('link', { name: 'Following' }))

    const following = await screen.findByRole('list', { name: 'Following' })
    expect(within(following).getByText('@erin')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Back to @bob' })).toHaveAttribute('href', '/u/bob')
  })

  it('loads the next page', async () => {
    signedInAs(ana)
    serveBob()
    server.use(
      http.get('/api/users/bob/followers', ({ request }) =>
        HttpResponse.json(
          new URL(request.url).searchParams.get('cursor') === 'next'
            ? { items: [makeUser('zed')], nextCursor: null }
            : { items: [makeUser('carl')], nextCursor: 'next' },
        ),
      ),
    )
    renderApp('/u/bob/followers')

    await userEvent.click(await screen.findByRole('button', { name: 'Load more' }))

    expect(await screen.findByText('@zed')).toBeInTheDocument()
    expect(screen.getByText('You are all caught up')).toBeInTheDocument()
  })

  it('explains an empty list', async () => {
    signedInAs(ana)
    serveBob()
    server.use(
      http.get('/api/users/bob/following', () =>
        HttpResponse.json({ items: [], nextCursor: null }),
      ),
    )
    renderApp('/u/bob/following')

    expect(await screen.findByText('@bob does not follow anyone yet.')).toBeInTheDocument()
  })

  it('says when the account does not exist', async () => {
    signedInAs(ana)
    const notFound = () => HttpResponse.json({ detail: 'User not found.' }, { status: 404 })
    server.use(
      http.get('/api/users/ghost', notFound),
      http.get('/api/users/ghost/followers', notFound),
    )
    renderApp('/u/ghost/followers')

    expect(await screen.findByText('This account does not exist')).toBeInTheDocument()
  })

  it('follows from the list at once, and has no button for yourself', async () => {
    signedInAs(ana)
    serveBob()
    let sent = false
    server.use(
      http.get('/api/users/bob/followers', () =>
        HttpResponse.json({
          items: [makeUser('carl'), makeUser('ana', { displayName: 'Ana' })],
          nextCursor: null,
        }),
      ),
      http.put('/api/users/carl/follow', async () => {
        await delay(50)
        sent = true
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderApp('/u/bob/followers')

    const follow = await screen.findByRole('button', { name: 'Follow @carl' })
    expect(screen.queryByRole('button', { name: 'Follow @ana' })).not.toBeInTheDocument()

    await userEvent.click(follow)

    expect(screen.getByRole('button', { name: 'Follow @carl' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )
    await waitFor(() => expect(sent).toBe(true))
    // The list on screen keeps its rows: it is only marked stale
    expect(screen.getByRole('button', { name: 'Follow @carl' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )
  })

  it('goes back to how it was when following fails', async () => {
    signedInAs(ana)
    serveBob()
    server.use(
      http.get('/api/users/bob/followers', () =>
        HttpResponse.json({ items: [makeUser('carl', { followedByMe: true })], nextCursor: null }),
      ),
      http.delete('/api/users/carl/follow', async () => {
        await delay(50)
        return HttpResponse.json({ detail: 'Server error.' }, { status: 500 })
      }),
    )
    renderApp('/u/bob/followers')

    await userEvent.click(await screen.findByRole('button', { name: 'Follow @carl' }))
    expect(screen.getByRole('button', { name: 'Follow @carl' })).toHaveAttribute(
      'aria-pressed',
      'false',
    )

    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Follow @carl' })).toHaveAttribute(
        'aria-pressed',
        'true',
      ),
    )
  })
})
