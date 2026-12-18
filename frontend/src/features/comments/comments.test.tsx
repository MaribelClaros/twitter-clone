import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { makeComment, makeTweet } from '../../test/fixtures'
import { renderApp } from '../../test/renderApp'
import { ana, server, signedInAs } from '../../test/server'

const tweet = makeTweet({ content: 'What do you think?', commentCount: 2 })
const fromBob = makeComment({ content: 'I like it' })
const fromAna = makeComment({
  content: 'Thanks!',
  author: { username: 'ana', displayName: 'Ana' },
})

/** The tweet and its comments, with the comments page answered by {@code pages}, one call after another. */
function serveTweet(...pages: { items: unknown[]; nextCursor: string | null }[]) {
  let call = 0
  server.use(
    http.get(`/api/tweets/${tweet.id}`, () => HttpResponse.json(tweet)),
    http.get(`/api/tweets/${tweet.id}/comments`, () =>
      HttpResponse.json(pages[Math.min(call++, pages.length - 1)]),
    ),
  )
}

const theTweet = () => screen.findByRole('article', { name: 'Tweet by Bob' })
const commentList = () => screen.findByRole('list', { name: 'Comments' })

describe('tweet page', () => {
  it('shows the tweet with its comments oldest first', async () => {
    signedInAs(ana)
    serveTweet({ items: [fromBob, fromAna], nextCursor: null })
    renderApp(`/tweets/${tweet.id}`)

    expect(await theTweet()).toHaveTextContent('What do you think?')
    expect(screen.getByText('2 comments')).toBeInTheDocument()
    const items = within(await commentList()).getAllByRole('listitem')
    expect(
      items.map((item) => within(item).getByRole('article').getAttribute('aria-label')),
    ).toEqual(['Comment by Bob', 'Comment by Ana'])
    expect(items[0]).toHaveTextContent('I like it')
    // On its own page, the tweet does not link to itself
    expect(
      within(await theTweet()).queryByRole('link', { name: /Comment/ }),
    ).not.toBeInTheDocument()
  })

  it('is reached from the comment button of a tweet in the timeline', async () => {
    signedInAs(ana)
    serveTweet({ items: [], nextCursor: null })
    server.use(
      http.get('/api/timeline', () => HttpResponse.json({ items: [tweet], nextCursor: null })),
    )
    const { router } = renderApp('/')

    await userEvent.click(
      within(await theTweet()).getByRole('link', { name: 'Comment, 2 comments' }),
    )

    expect(router.state.location.pathname).toBe(`/tweets/${tweet.id}`)
    expect(await screen.findByRole('heading', { name: 'Tweet' })).toBeInTheDocument()
    expect(await screen.findByText('No comments yet. Be the first to comment.')).toBeInTheDocument()
  })

  it('says so when the tweet does not exist', async () => {
    signedInAs(ana)
    server.use(
      http.get('/api/tweets/missing', () =>
        HttpResponse.json({ detail: 'Tweet not found.' }, { status: 404 }),
      ),
    )
    renderApp('/tweets/missing')

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'This tweet does not exist or was deleted',
    )
  })

  it('posts a comment, shows it last and counts it', async () => {
    signedInAs(ana)
    serveTweet({ items: [fromBob], nextCursor: null })
    const posted = makeComment({
      content: 'Me too',
      author: { username: 'ana', displayName: 'Ana' },
    })
    let body: unknown
    server.use(
      http.post(`/api/tweets/${tweet.id}/comments`, async ({ request }) => {
        body = await request.json()
        return HttpResponse.json(posted, { status: 201 })
      }),
    )
    renderApp(`/tweets/${tweet.id}`)
    await commentList()

    const box = screen.getByRole('textbox', { name: 'Write a comment' })
    await userEvent.type(box, 'Me too')
    await userEvent.click(screen.getByRole('button', { name: 'Comment' }))

    await waitFor(() =>
      expect(
        within(screen.getByRole('list', { name: 'Comments' })).getAllByRole('listitem'),
      ).toHaveLength(2),
    )
    expect(body).toEqual({ content: 'Me too' })
    expect(
      within(screen.getByRole('list', { name: 'Comments' })).getAllByRole('listitem')[1],
    ).toHaveTextContent('Me too')
    expect(screen.getByText('3 comments')).toBeInTheDocument()
    expect(box).toHaveValue('')
  })

  it('keeps the text and explains why when commenting fails', async () => {
    signedInAs(ana)
    serveTweet({ items: [], nextCursor: null })
    server.use(
      http.post(`/api/tweets/${tweet.id}/comments`, () =>
        HttpResponse.json({ detail: 'Tweet not found.' }, { status: 404 }),
      ),
    )
    renderApp(`/tweets/${tweet.id}`)

    const box = await screen.findByRole('textbox', { name: 'Write a comment' })
    await userEvent.type(box, 'Hello')
    await userEvent.click(screen.getByRole('button', { name: 'Comment' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Tweet not found.')
    expect(box).toHaveValue('Hello')
  })

  it('leaves a new comment for the last page when there are more to load', async () => {
    signedInAs(ana)
    const later = makeComment({ content: 'A later comment' })
    const posted = makeComment({
      content: 'Mine',
      author: { username: 'ana', displayName: 'Ana' },
    })
    serveTweet(
      { items: [fromBob], nextCursor: 'next' },
      { items: [later, posted], nextCursor: null },
    )
    server.use(
      http.post(`/api/tweets/${tweet.id}/comments`, () =>
        HttpResponse.json(posted, { status: 201 }),
      ),
    )
    renderApp(`/tweets/${tweet.id}`)
    await commentList()

    await userEvent.type(screen.getByRole('textbox', { name: 'Write a comment' }), 'Mine')
    await userEvent.click(screen.getByRole('button', { name: 'Comment' }))
    expect(await screen.findByText('3 comments')).toBeInTheDocument()
    expect(screen.queryByText('Mine')).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Load more' }))

    await waitFor(() =>
      expect(
        within(screen.getByRole('list', { name: 'Comments' })).getAllByRole('listitem'),
      ).toHaveLength(3),
    )
    const items = within(screen.getByRole('list', { name: 'Comments' })).getAllByRole('listitem')
    expect(items.map((item) => item.textContent)).toEqual([
      expect.stringContaining('I like it'),
      expect.stringContaining('A later comment'),
      expect.stringContaining('Mine'),
    ])
  })

  it('likes the tweet from its page', async () => {
    signedInAs(ana)
    serveTweet({ items: [], nextCursor: null })
    server.use(
      http.put(`/api/tweets/${tweet.id}/like`, () =>
        HttpResponse.json({ likeCount: 1, likedByMe: true }),
      ),
    )
    renderApp(`/tweets/${tweet.id}`)

    await userEvent.click(within(await theTweet()).getByRole('button', { name: 'Like, 0 likes' }))

    expect(
      await within(await theTweet()).findByRole('button', { name: 'Like, 1 like' }),
    ).toHaveAttribute('aria-pressed', 'true')
  })

  it('deletes only your own comments, once the server confirms', async () => {
    signedInAs(ana)
    serveTweet({ items: [fromBob, fromAna], nextCursor: null })
    server.use(
      http.delete(`/api/comments/${fromAna.id}`, async () => {
        await delay(50)
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderApp(`/tweets/${tweet.id}`)

    const bobs = await screen.findByRole('article', { name: 'Comment by Bob' })
    expect(within(bobs).queryByRole('button', { name: 'Delete comment' })).not.toBeInTheDocument()

    const mine = screen.getByRole('article', { name: 'Comment by Ana' })
    await userEvent.click(within(mine).getByRole('button', { name: 'Delete comment' }))
    const question = within(mine).getByRole('group', { name: 'Delete this comment?' })
    await userEvent.click(within(question).getByRole('button', { name: 'Delete' }))
    expect(screen.getByText('Thanks!')).toBeInTheDocument()

    await waitFor(() => expect(screen.queryByText('Thanks!')).not.toBeInTheDocument())
    expect(screen.getByText('1 comment')).toBeInTheDocument()
    expect(screen.getByText('I like it')).toBeInTheDocument()
  })

  it('goes home after deleting the tweet from its page', async () => {
    signedInAs(ana)
    const mine = makeTweet({
      content: 'Soon gone',
      author: { username: 'ana', displayName: 'Ana' },
    })
    server.use(
      http.get(`/api/tweets/${mine.id}`, () => HttpResponse.json(mine)),
      http.get(`/api/tweets/${mine.id}/comments`, () =>
        HttpResponse.json({ items: [], nextCursor: null }),
      ),
      http.delete(`/api/tweets/${mine.id}`, () => new HttpResponse(null, { status: 204 })),
    )
    const { router } = renderApp(`/tweets/${mine.id}`)

    const card = await screen.findByRole('article', { name: 'Tweet by Ana' })
    await userEvent.click(within(card).getByRole('button', { name: 'Delete tweet' }))
    await userEvent.click(within(card).getByRole('button', { name: 'Delete' }))

    await waitFor(() => expect(router.state.location.pathname).toBe('/'))
    expect(await screen.findByRole('heading', { name: 'Home' })).toBeInTheDocument()
  })

  it('goes back to where the user came from', async () => {
    signedInAs(ana)
    serveTweet({ items: [], nextCursor: null })
    server.use(
      http.get('/api/timeline', () => HttpResponse.json({ items: [tweet], nextCursor: null })),
    )
    const { router } = renderApp('/')
    await userEvent.click(within(await theTweet()).getByRole('link', { name: /Comment/ }))

    await userEvent.click(await screen.findByRole('button', { name: 'Back' }))

    expect(router.state.location.pathname).toBe('/')
  })

  it('goes home when opened directly', async () => {
    signedInAs(ana)
    serveTweet({ items: [], nextCursor: null })
    const { router } = renderApp(`/tweets/${tweet.id}`)

    await userEvent.click(await screen.findByRole('button', { name: 'Back' }))

    expect(router.state.location.pathname).toBe('/')
  })
})
