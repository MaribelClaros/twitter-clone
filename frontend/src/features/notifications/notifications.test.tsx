import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { FakeEventSource } from '../../test/fakeEventSource'
import { makeNotification } from '../../test/fixtures'
import { renderApp } from '../../test/renderApp'
import { ana, server, signedInAs } from '../../test/server'

async function sidebarLink(name: string | RegExp) {
  const sidebar = await screen.findByRole('complementary', { name: 'Sidebar' })
  return within(sidebar).findByRole('link', { name })
}

/** Answers the unread count with whatever the variable holds when asked. */
function unreadCountIs(read: () => number) {
  server.use(
    http.get('/api/notifications/unread-count', () => HttpResponse.json({ count: read() })),
  )
}

describe('notifications', () => {
  it('lists follows and likes, and marks them read up to the newest shown', async () => {
    signedInAs(ana)
    const like = makeNotification({
      type: 'like',
      actor: { username: 'carl', displayName: 'Carl' },
      tweet: { id: 't1', content: 'My liked tweet' },
    })
    const follow = makeNotification({ actor: { username: 'bob', displayName: 'Bob' } })
    let unread = 2
    const marked: unknown[] = []
    unreadCountIs(() => unread)
    server.use(
      http.get('/api/notifications', () =>
        HttpResponse.json({ items: [like, follow], nextCursor: null }),
      ),
      http.post('/api/notifications/read', async ({ request }) => {
        marked.push(await request.json())
        unread = 0
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderApp('/notifications')

    const list = await screen.findByRole('list', { name: 'Notifications' })
    const [first, second] = within(list).getAllByRole('listitem')
    expect(first).toHaveTextContent('New: Carl liked your tweet')
    expect(first).toHaveTextContent('My liked tweet')
    expect(within(first!).getByRole('link', { name: 'Carl' })).toHaveAttribute('href', '/u/carl')
    expect(within(first!).getByRole('link', { name: 'your tweet' })).toHaveAttribute(
      'href',
      '/tweets/t1',
    )
    expect(second).toHaveTextContent('New: Bob followed you')

    expect(await sidebarLink('Notifications')).toBeInTheDocument()
    expect(marked).toEqual([{ upToId: like.id }])
    // Still highlighted on this visit, so the user sees what was new
    expect(first).toHaveTextContent('New:')
  })

  it('shows a comment with its text and links to the tweet', async () => {
    signedInAs(ana)
    const comment = makeNotification({
      type: 'comment',
      actor: { username: 'carl', displayName: 'Carl' },
      tweet: { id: 't1', content: 'My tweet' },
      comment: { id: 'c1', content: 'Great point' },
      read: true,
    })
    server.use(
      http.get('/api/notifications', () =>
        HttpResponse.json({ items: [comment], nextCursor: null }),
      ),
    )
    renderApp('/notifications')

    const list = await screen.findByRole('list', { name: 'Notifications' })
    const [row] = within(list).getAllByRole('listitem')
    expect(row).toHaveTextContent('Carl commented on your tweet')
    expect(row).toHaveTextContent('Great point')
    expect(row).toHaveTextContent('My tweet')
    expect(within(row!).getByRole('link', { name: 'your tweet' })).toHaveAttribute(
      'href',
      '/tweets/t1',
    )
  })

  it('does not mark anything when the newest is already read', async () => {
    signedInAs(ana)
    let marks = 0
    server.use(
      http.get('/api/notifications', () =>
        HttpResponse.json({ items: [makeNotification({ read: true })], nextCursor: null }),
      ),
      http.post('/api/notifications/read', () => {
        marks += 1
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderApp('/notifications')

    expect(await screen.findByText('followed you', { exact: false })).not.toHaveTextContent('New:')
    expect(marks).toBe(0)
  })

  it('loads older notifications page by page', async () => {
    signedInAs(ana)
    const newer = makeNotification({ read: true, actor: { username: 'bob', displayName: 'Bob' } })
    const older = makeNotification({ read: true, actor: { username: 'dan', displayName: 'Dan' } })
    server.use(
      http.get('/api/notifications', ({ request }) =>
        HttpResponse.json(
          new URL(request.url).searchParams.get('cursor') === 'next'
            ? { items: [older], nextCursor: null }
            : { items: [newer], nextCursor: 'next' },
        ),
      ),
    )
    renderApp('/notifications')

    await userEvent.click(await screen.findByRole('button', { name: 'Load more' }))

    expect(await screen.findByRole('link', { name: 'Dan' })).toBeInTheDocument()
  })

  it('explains an empty list', async () => {
    signedInAs(ana)
    server.use(
      http.get('/api/notifications', () => HttpResponse.json({ items: [], nextCursor: null })),
    )
    renderApp('/notifications')

    expect(await screen.findByText(/No notifications yet/)).toBeInTheDocument()
  })

  it('offers to try again when loading fails', async () => {
    signedInAs(ana)
    let attempts = 0
    server.use(
      http.get('/api/notifications', () => {
        attempts += 1
        return attempts === 1
          ? HttpResponse.json({ detail: 'Boom' }, { status: 400 })
          : HttpResponse.json({ items: [makeNotification({ read: true })], nextCursor: null })
      }),
    )
    renderApp('/notifications')

    await userEvent.click(await screen.findByRole('button', { name: 'Try again' }))

    expect(await screen.findByRole('list', { name: 'Notifications' })).toBeInTheDocument()
  })
})

describe('unread badge', () => {
  it('shows the count in the navigation', async () => {
    signedInAs(ana)
    unreadCountIs(() => 3)
    renderApp('/')

    expect(await sidebarLink('Notifications, 3 unread')).toHaveAttribute('href', '/notifications')
    expect(
      within(screen.getByRole('complementary', { name: 'Sidebar' })).getByText('3'),
    ).toBeVisible()
  })

  it('stops counting at 99', async () => {
    signedInAs(ana)
    unreadCountIs(() => 100)
    renderApp('/')

    expect(await sidebarLink('Notifications, more than 99 unread')).toBeInTheDocument()
    expect(
      within(screen.getByRole('complementary', { name: 'Sidebar' })).getByText('99+'),
    ).toBeVisible()
  })

  it('updates live when a notification arrives', async () => {
    signedInAs(ana)
    let unread = 0
    unreadCountIs(() => unread)
    renderApp('/')
    expect(await sidebarLink('Notifications')).toBeInTheDocument()

    unread = 1
    FakeEventSource.open().emit('notification')

    expect(await sidebarLink('Notifications, 1 unread')).toBeInTheDocument()
  })

  it('catches up after the stream reconnects, since events sent meanwhile are lost', async () => {
    signedInAs(ana)
    let unread = 0
    let asked = 0
    server.use(
      http.get('/api/notifications/unread-count', () => {
        asked += 1
        return HttpResponse.json({ count: unread })
      }),
    )
    renderApp('/')
    expect(await sidebarLink('Notifications')).toBeInTheDocument()
    const stream = FakeEventSource.open()

    stream.emit('ready')
    // The first connection comes with the page, which loads the count anyway
    expect(asked).toBe(1)

    unread = 4
    stream.emit('ready')

    expect(await sidebarLink('Notifications, 4 unread')).toBeInTheDocument()
  })

  it('opens the stream once signed in and closes it on logout', async () => {
    signedInAs(ana)
    server.use(http.post('/api/auth/logout', () => new HttpResponse(null, { status: 204 })))
    renderApp('/')
    await sidebarLink('Notifications')
    const stream = FakeEventSource.open()
    expect(stream.url).toBe('/api/events')

    await userEvent.click(
      within(screen.getByRole('complementary', { name: 'Sidebar' })).getByRole('button', {
        name: 'Log out',
      }),
    )

    await waitFor(() => expect(stream.closed).toBe(true))
  })
})
