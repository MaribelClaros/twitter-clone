import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { makeTweet } from '../../test/fixtures'
import { renderApp } from '../../test/renderApp'
import { ana, server, signedInAs } from '../../test/server'

const mine = makeTweet({ content: 'My own tweet', author: { username: 'ana', displayName: 'Ana' } })
const theirs = makeTweet({
  content: 'Bob says hi',
  author: { username: 'bob', displayName: 'Bob' },
})

function serveTimeline() {
  server.use(
    http.get('/api/timeline', () => HttpResponse.json({ items: [mine, theirs], nextCursor: null })),
  )
}

const myTweet = () => screen.findByRole('article', { name: 'Tweet by Ana' })

describe('delete tweet', () => {
  it('is offered only on your own tweets', async () => {
    signedInAs(ana)
    serveTimeline()
    renderApp('/')

    expect(
      within(await myTweet()).getByRole('button', { name: 'Delete tweet' }),
    ).toBeInTheDocument()
    const bobs = screen.getByRole('article', { name: 'Tweet by Bob' })
    expect(within(bobs).queryByRole('button', { name: 'Delete tweet' })).not.toBeInTheDocument()
  })

  it('asks first and removes the tweet once the server confirms', async () => {
    signedInAs(ana)
    serveTimeline()
    let deleted = false
    server.use(
      http.delete(`/api/tweets/${mine.id}`, async () => {
        await delay(50)
        deleted = true
        return new HttpResponse(null, { status: 204 })
      }),
    )
    renderApp('/')
    const tweet = await myTweet()

    await userEvent.click(within(tweet).getByRole('button', { name: 'Delete tweet' }))
    const question = within(tweet).getByRole('group', { name: 'Delete this tweet?' })
    expect(within(question).getByRole('button', { name: 'Cancel' })).toHaveFocus()

    await userEvent.click(within(question).getByRole('button', { name: 'Delete' }))
    // Not optimistic: it stays until the server answers
    expect(screen.getByText('My own tweet')).toBeInTheDocument()

    await waitFor(() => expect(screen.queryByText('My own tweet')).not.toBeInTheDocument())
    expect(deleted).toBe(true)
    expect(screen.getByText('Bob says hi')).toBeInTheDocument()
  })

  it('does nothing when cancelled and gives the focus back', async () => {
    signedInAs(ana)
    serveTimeline()
    renderApp('/')
    const tweet = await myTweet()

    await userEvent.click(within(tweet).getByRole('button', { name: 'Delete tweet' }))
    await userEvent.click(within(tweet).getByRole('button', { name: 'Cancel' }))

    await waitFor(() =>
      expect(within(tweet).getByRole('button', { name: 'Delete tweet' })).toHaveFocus(),
    )
    expect(screen.getByText('My own tweet')).toBeInTheDocument()
  })

  it('keeps the tweet and says so when deleting fails', async () => {
    signedInAs(ana)
    serveTimeline()
    server.use(
      http.delete(`/api/tweets/${mine.id}`, () =>
        HttpResponse.json({ detail: 'Server error.' }, { status: 500 }),
      ),
    )
    renderApp('/')
    const tweet = await myTweet()

    await userEvent.click(within(tweet).getByRole('button', { name: 'Delete tweet' }))
    await userEvent.click(within(tweet).getByRole('button', { name: 'Delete' }))

    expect(await within(tweet).findByRole('alert')).toHaveTextContent(
      'Could not delete. Try again.',
    )
    expect(screen.getByText('My own tweet')).toBeInTheDocument()
  })

  it('removes a tweet that was already deleted elsewhere', async () => {
    signedInAs(ana)
    serveTimeline()
    server.use(
      http.delete(`/api/tweets/${mine.id}`, () =>
        HttpResponse.json({ detail: 'Tweet not found.' }, { status: 404 }),
      ),
    )
    renderApp('/')
    const tweet = await myTweet()

    await userEvent.click(within(tweet).getByRole('button', { name: 'Delete tweet' }))
    await userEvent.click(within(tweet).getByRole('button', { name: 'Delete' }))

    await waitFor(() => expect(screen.queryByText('My own tweet')).not.toBeInTheDocument())
  })
})
