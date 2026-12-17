import { api } from '../../api/client'
import type { UserSummary } from '../users/api'
import { userListsKey } from '../users/cache'

/** The backend's limit on a search, in code points after trimming. */
export const SEARCH_MAX_LENGTH = 50

/** Up to 20 users, best matches first. The query must be trimmed, not blank and within the limit. */
export function searchUsers(
  query: string,
  signal?: AbortSignal,
): Promise<{ items: UserSummary[] }> {
  return api<{ items: UserSummary[] }>(`/search/users?q=${encodeURIComponent(query)}`, { signal })
}

/** Under the user lists prefix, so following someone from the results updates them too. */
export const searchKey = (query: string) =>
  [...userListsKey, 'search', query.toLowerCase()] as const
