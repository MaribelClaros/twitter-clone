import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useEffect, useId, useRef, useState } from 'react'
import { useSearchParams } from 'react-router'
import { Button } from '../../components/ui/Button'
import { SearchIcon } from '../../components/ui/icons'
import { codePoints } from '../users/schemas'
import { UserList } from '../users/UserList'
import { SEARCH_MAX_LENGTH, searchKey, searchUsers } from './api'

const DEBOUNCE_MS = 300

/**
 * Finds users by username or display name. The query lives in the URL, so a search can be shared and the back
 * button returns to it.
 */
export function SearchPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const urlQuery = searchParams.get('q') ?? ''
  const [input, setInput] = useState(urlQuery)
  // The last query this page wrote to the URL. Any other value there came from outside
  const [writtenQuery, setWrittenQuery] = useState(urlQuery)
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined)
  const inputId = useId()

  useEffect(() => () => clearTimeout(timer.current), [])

  // The Search link or the back button changed the URL, so the box shows that query
  if (urlQuery !== writtenQuery) {
    setWrittenQuery(urlQuery)
    setInput(urlQuery)
  }

  function onChange(value: string) {
    setInput(value)
    clearTimeout(timer.current)
    // Waits for a pause in typing, so a word sends one request and not one per key
    timer.current = setTimeout(() => {
      setWrittenQuery(value)
      // Replace, so every pause does not become a history entry
      setSearchParams(value ? { q: value } : {}, { replace: true })
    }, DEBOUNCE_MS)
  }

  const query = urlQuery.trim()
  const tooLong = codePoints(query) > SEARCH_MAX_LENGTH
  const results = useQuery({
    queryKey: searchKey(query),
    queryFn: ({ signal }) => searchUsers(query, signal),
    enabled: query.length > 0 && !tooLong,
    // Keeps the last results on screen while the next ones load, instead of flashing a loading state per key
    placeholderData: keepPreviousData,
  })

  return (
    <>
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/90 px-4 py-3 backdrop-blur">
        <h1 className="sr-only">Search</h1>
        <label htmlFor={inputId} className="sr-only">
          Search users
        </label>
        <div className="flex items-center gap-2 rounded-full bg-slate-100 px-4 py-2 text-slate-500 focus-within:bg-white focus-within:ring-2 focus-within:ring-sky-500">
          <SearchIcon />
          <input
            id={inputId}
            type="search"
            value={input}
            onChange={(event) => onChange(event.target.value)}
            placeholder="Search users"
            autoComplete="off"
            autoFocus
            className="w-full bg-transparent text-slate-900 outline-none placeholder:text-slate-500"
          />
        </div>
      </header>

      {query.length === 0 ? (
        <p className="p-6 text-center text-slate-500">Find people by their name or username.</p>
      ) : tooLong ? (
        <p role="alert" className="p-6 text-center text-slate-600">
          Search for at most {SEARCH_MAX_LENGTH} characters.
        </p>
      ) : results.isPending ? (
        <p role="status" className="p-6 text-center text-slate-500">
          Searching…
        </p>
      ) : results.isError ? (
        <div role="alert" className="p-6 text-center text-slate-600">
          <p>Could not search right now.</p>
          <Button variant="secondary" className="mt-3" onClick={() => results.refetch()}>
            Try again
          </Button>
        </div>
      ) : (
        <div className={results.isPlaceholderData ? 'opacity-60' : undefined}>
          <UserList
            users={results.data.items}
            label="Search results"
            emptyMessage={`No users match "${query}".`}
          />
        </div>
      )}
    </>
  )
}
