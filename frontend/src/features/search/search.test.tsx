import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { makeUser } from '../../test/fixtures'
import { renderApp } from '../../test/renderApp'
import { ana, server, signedInAs } from '../../test/server'

/** Answers searches with the given users and records every query the page sent. */
function serveSearch(results: Record<string, ReturnType<typeof makeUser>[]>) {
  const queries: string[] = []
  server.use(
    http.get('/api/search/users', ({ request }) => {
      const q = new URL(request.url).searchParams.get('q') ?? ''
      queries.push(q)
      return HttpResponse.json({ items: results[q] ?? [] })
    }),
  )
  return queries
}

const searchField = () => screen.findByRole('searchbox', { name: 'Search users' })

describe('search', () => {
  it('searches once the user stops typing and keeps the query in the URL', async () => {
    signedInAs(ana)
    const queries = serveSearch({ carl: [makeUser('carl', { bio: 'Plays chess' })] })
    const { router } = renderApp('/search')

    expect(await screen.findByText('Find people by their name or username.')).toBeInTheDocument()
    await userEvent.type(await searchField(), 'carl')

    const results = await screen.findByRole('list', { name: 'Search results' })
    expect(within(results).getByText('@carl')).toBeInTheDocument()
    expect(within(results).getByText('Plays chess')).toBeInTheDocument()
    expect(queries).toEqual(['carl'])
    expect(router.state.location.search).toBe('?q=carl')
  })

  it('runs the search in the URL when the page opens', async () => {
    signedInAs(ana)
    serveSearch({ dana: [makeUser('dana')] })
    renderApp('/search?q=dana')

    expect(await screen.findByText('@dana')).toBeInTheDocument()
    expect(await searchField()).toHaveValue('dana')
  })

  it('sends the query trimmed and never sends a blank one', async () => {
    signedInAs(ana)
    const queries = serveSearch({ erin: [makeUser('erin')] })
    renderApp('/search')

    await userEvent.type(await searchField(), '   ')
    await new Promise((resolve) => setTimeout(resolve, 400))
    expect(queries).toEqual([])
    expect(screen.getByText('Find people by their name or username.')).toBeInTheDocument()

    await userEvent.type(await searchField(), 'erin ')
    expect(await screen.findByText('@erin')).toBeInTheDocument()
    expect(queries).toEqual(['erin'])
  })

  it('says when nothing matches', async () => {
    signedInAs(ana)
    serveSearch({})
    renderApp('/search?q=nobody')

    expect(await screen.findByText('No users match "nobody".')).toBeInTheDocument()
  })

  it('does not send a query over the backend limit', async () => {
    signedInAs(ana)
    const queries = serveSearch({})
    renderApp(`/search?q=${'a'.repeat(51)}`)

    expect(await screen.findByText('Search for at most 50 characters.')).toBeInTheDocument()
    expect(queries).toEqual([])
  })

  it('follows from the results at once', async () => {
    signedInAs(ana)
    serveSearch({ carl: [makeUser('carl')] })
    server.use(http.put('/api/users/carl/follow', () => new HttpResponse(null, { status: 204 })))
    renderApp('/search?q=carl')

    await userEvent.click(await screen.findByRole('button', { name: 'Follow @carl' }))

    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Follow @carl' })).toHaveAttribute(
        'aria-pressed',
        'true',
      ),
    )
  })

  it('opens the search page from the side box', async () => {
    signedInAs(ana)
    serveSearch({ bob: [makeUser('bob')] })
    const { router } = renderApp('/')
    const sideBox = within(await screen.findByRole('complementary', { name: 'Search' }))

    await userEvent.type(sideBox.getByRole('searchbox', { name: 'Search users' }), ' bob {Enter}')

    expect(await screen.findByText('@bob')).toBeInTheDocument()
    expect(router.state.location.search).toBe('?q=bob')
    // The page has its own field, so the side box is gone
    expect(screen.getAllByRole('searchbox')).toHaveLength(1)
  })

  it('shows the new query when the URL changes from outside', async () => {
    signedInAs(ana)
    serveSearch({ carl: [makeUser('carl')] })
    const { router } = renderApp('/search?q=carl')
    await screen.findByText('@carl')

    await router.navigate('/search')

    await waitFor(async () => expect(await searchField()).toHaveValue(''))
    expect(screen.getByText('Find people by their name or username.')).toBeInTheDocument()
  })
})
