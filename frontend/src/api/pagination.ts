/** A page of a list paginated by cursor, as the backend returns it. `nextCursor` is null on the last page. */
export type CursorPage<T> = {
  items: T[]
  nextCursor: string | null
}
