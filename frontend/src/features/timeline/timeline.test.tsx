import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { makeTweet } from '../../test/fixtures'
import { renderApp } from '../../test/renderApp'
import { ana, server, signedInAs } from '../../test/server'

describe('timeline', () => {
  it('shows tweets page by page', async () => {
    signedInAs(ana)
    const first = makeTweet({ content: 'First page' })
    const second = makeTweet({ content: 'Second page' })
    server.use(
      http.get('/api/timeline', ({ request }) => {
        const cursor = new URL(request.url).searchParams.get('cursor')
        return HttpResponse.json(
          cursor === 'next'
            ? { items: [second], nextCursor: null }
            : { items: [first], nextCursor: 'next' },
        )
      }),
    )
    renderApp('/')

    expect(await screen.findByText('First page')).toBeInTheDocument()
    expect(screen.queryByText('Second page')).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Load more' }))

    expect(await screen.findByText('Second page')).toBeInTheDocument()
    expect(screen.getByText('You are all caught up')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Load more' })).not.toBeInTheDocument()
  })

  it('explains an empty timeline', async () => {
    signedInAs(ana)
    renderApp('/')

    expect(await screen.findByText(/Your timeline is empty/)).toBeInTheDocument()
  })

  it('offers to try again when loading fails', async () => {
    signedInAs(ana)
    let attempts = 0
    server.use(
      http.get('/api/timeline', () => {
        attempts += 1
        return attempts === 1
          ? HttpResponse.json({ detail: 'Boom' }, { status: 400 })
          : HttpResponse.json({ items: [makeTweet({ content: 'Back again' })], nextCursor: null })
      }),
    )
    renderApp('/')

    await userEvent.click(await screen.findByRole('button', { name: 'Try again' }))

    expect(await screen.findByText('Back again')).toBeInTheDocument()
  })

  it('keeps line breaks and shows the author', async () => {
    signedInAs(ana)
    server.use(
      http.get('/api/timeline', () =>
        HttpResponse.json({
          items: [
            makeTweet({
              content: 'line one\nline two',
              author: { username: 'carl', displayName: 'Carl Q' },
            }),
          ],
          nextCursor: null,
        }),
      ),
    )
    renderApp('/')

    const tweet = await screen.findByRole('article', { name: 'Tweet by Carl Q' })
    expect(within(tweet).getByText('@carl')).toBeInTheDocument()
    expect(within(tweet).getByText(/line one/).textContent).toBe('line one\nline two')
  })
})

describe('composer', () => {
  it('counts characters the way the backend does and blocks what it would reject', async () => {
    signedInAs(ana)
    renderApp('/')
    const textbox = await screen.findByRole('textbox', { name: 'What is happening?' })
    const post = screen.getByRole('button', { name: 'Post' })

    expect(screen.getByText('280 characters left')).toBeInTheDocument()
    expect(post).toBeDisabled()

    await userEvent.type(textbox, '   ')
    expect(post).toBeDisabled()

    await userEvent.clear(textbox)
    await userEvent.type(textbox, '😀😀')
    expect(screen.getByText('278 characters left')).toBeInTheDocument()
    expect(post).toBeEnabled()

    await userEvent.clear(textbox)
    await userEvent.click(textbox)
    await userEvent.paste('a'.repeat(281))
    expect(screen.getByText('-1 characters left')).toBeInTheDocument()
    expect(post).toBeDisabled()
  })

  it('posts and shows the new tweet first', async () => {
    signedInAs(ana)
    let sent: unknown
    server.use(
      http.get('/api/timeline', () =>
        HttpResponse.json({ items: [makeTweet({ content: 'Older tweet' })], nextCursor: null }),
      ),
      http.post('/api/tweets', async ({ request }) => {
        sent = await request.json()
        return HttpResponse.json(
          makeTweet({ content: 'Hello Flock', author: { username: 'ana', displayName: 'Ana' } }),
          { status: 201 },
        )
      }),
    )
    renderApp('/')
    await screen.findByText('Older tweet')

    await userEvent.type(screen.getByRole('textbox', { name: 'What is happening?' }), 'Hello Flock')
    await userEvent.click(screen.getByRole('button', { name: 'Post' }))

    // The old tweet is already on screen, so wait for the new one before reading the order
    await screen.findByText('Hello Flock')
    const tweets = screen.getAllByRole('article')
    expect(tweets[0]).toHaveTextContent('Hello Flock')
    expect(tweets[1]).toHaveTextContent('Older tweet')
    expect(sent).toEqual({ content: 'Hello Flock' })
    expect(screen.getByRole('textbox', { name: 'What is happening?' })).toHaveValue('')
  })

  it('keeps the text and explains when posting fails', async () => {
    signedInAs(ana)
    server.use(
      http.post('/api/tweets', () =>
        HttpResponse.json({ detail: 'Too many tweets. Try again later.' }, { status: 429 }),
      ),
    )
    renderApp('/')

    await userEvent.type(
      await screen.findByRole('textbox', { name: 'What is happening?' }),
      'Hello',
    )
    await userEvent.click(screen.getByRole('button', { name: 'Post' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Too many tweets. Try again later.')
    expect(screen.getByRole('textbox', { name: 'What is happening?' })).toHaveValue('Hello')
  })
})

describe('likes', () => {
  it('shows the like at once and then the count from the server', async () => {
    signedInAs(ana)
    const tweet = makeTweet({ likeCount: 4 })
    server.use(
      http.get('/api/timeline', () => HttpResponse.json({ items: [tweet], nextCursor: null })),
      http.put(`/api/tweets/${tweet.id}/like`, async () => {
        await delay(50)
        // Someone else liked it meanwhile, so the real count is higher than the guess
        return HttpResponse.json({ likeCount: 7, likedByMe: true })
      }),
    )
    renderApp('/')

    await userEvent.click(await screen.findByRole('button', { name: 'Like, 4 likes' }))

    const liked = screen.getByRole('button', { name: 'Like, 5 likes' })
    expect(liked).toHaveAttribute('aria-pressed', 'true')
    expect(await screen.findByRole('button', { name: 'Like, 7 likes' })).toBeInTheDocument()
  })

  it('unlikes', async () => {
    signedInAs(ana)
    const tweet = makeTweet({ likeCount: 1, likedByMe: true })
    server.use(
      http.get('/api/timeline', () => HttpResponse.json({ items: [tweet], nextCursor: null })),
      http.delete(`/api/tweets/${tweet.id}/like`, () =>
        HttpResponse.json({ likeCount: 0, likedByMe: false }),
      ),
    )
    renderApp('/')

    await userEvent.click(await screen.findByRole('button', { name: 'Like, 1 like' }))

    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Like, 0 likes' })).toHaveAttribute(
        'aria-pressed',
        'false',
      ),
    )
  })

  it('goes back to how it was when the request fails', async () => {
    signedInAs(ana)
    const tweet = makeTweet({ likeCount: 2 })
    server.use(
      http.get('/api/timeline', () => HttpResponse.json({ items: [tweet], nextCursor: null })),
      http.put(`/api/tweets/${tweet.id}/like`, async () => {
        await delay(50)
        return HttpResponse.json({ detail: 'Tweet not found.' }, { status: 404 })
      }),
    )
    renderApp('/')

    await userEvent.click(await screen.findByRole('button', { name: 'Like, 2 likes' }))
    expect(screen.getByRole('button', { name: 'Like, 3 likes' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )

    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Like, 2 likes' })).toHaveAttribute(
        'aria-pressed',
        'false',
      ),
    )
  })
})
