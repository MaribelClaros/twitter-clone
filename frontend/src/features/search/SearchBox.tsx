import { useId, useState, type FormEvent } from 'react'
import { createSearchParams, useNavigate } from 'react-router'
import { SearchIcon } from '../../components/ui/icons'

/** A search field for the side column. Enter opens the search page with the results. */
export function SearchBox() {
  const navigate = useNavigate()
  const [value, setValue] = useState('')
  const inputId = useId()

  function onSubmit(event: FormEvent) {
    event.preventDefault()
    const query = value.trim()
    if (query) {
      void navigate({ pathname: '/search', search: createSearchParams({ q: query }).toString() })
      setValue('')
    }
  }

  return (
    <form role="search" onSubmit={onSubmit}>
      <label htmlFor={inputId} className="sr-only">
        Search users
      </label>
      <div className="flex items-center gap-2 rounded-full bg-slate-100 px-4 py-2 text-slate-500 focus-within:bg-white focus-within:ring-2 focus-within:ring-sky-500">
        <SearchIcon />
        <input
          id={inputId}
          type="search"
          value={value}
          onChange={(event) => setValue(event.target.value)}
          placeholder="Search users"
          autoComplete="off"
          className="w-full bg-transparent text-slate-900 outline-none placeholder:text-slate-500"
        />
      </div>
    </form>
  )
}
