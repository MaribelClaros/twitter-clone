import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query'
import { ApiError } from '../api/client'
import { currentUserKey, switchUser } from '../features/auth/session'

/**
 * The app's query client. A 401 from any request means the session ended, for example because it expired, so the
 * current user is cleared and the route guard sends the user to login.
 */
export function createQueryClient(): QueryClient {
  const queryClient: QueryClient = new QueryClient({
    queryCache: new QueryCache({ onError: handleSessionEnd }),
    mutationCache: new MutationCache({ onError: handleSessionEnd }),
    defaultOptions: {
      queries: {
        // A client error will not change by asking again
        retry: (failureCount, error) =>
          !(error instanceof ApiError && error.status < 500) && failureCount < 2,
      },
    },
  })

  function handleSessionEnd(error: unknown) {
    // A failed login is also a 401, but it never had a session to end
    if (
      error instanceof ApiError &&
      error.status === 401 &&
      queryClient.getQueryData(currentUserKey)
    ) {
      switchUser(queryClient, null)
    }
  }

  return queryClient
}
