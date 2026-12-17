import {
  hashKey,
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
} from '@tanstack/react-query'
import { fetchCurrentUser, login, logout, register, type CurrentUser } from './api'

/** Query key of the signed-in user. Its data is null when there is no session. */
export const currentUserKey = ['auth', 'me'] as const

/** The signed-in user. Loaded once and then kept up to date by login, register, logout and any 401. */
export function useCurrentUser() {
  return useQuery({
    queryKey: currentUserKey,
    queryFn: fetchCurrentUser,
    staleTime: Infinity,
    retry: false,
  })
}

/**
 * Sets who is signed in after login, register, logout or an ended session. Everything else cached belonged to the
 * previous user and is dropped, so it is never shown to the next one. The current user query itself is kept and
 * updated, because the route guards are subscribed to it and would miss a replaced one.
 */
export function switchUser(queryClient: QueryClient, user: CurrentUser | null) {
  const currentUserHash = hashKey(currentUserKey)
  queryClient.removeQueries({ predicate: (query) => query.queryHash !== currentUserHash })
  queryClient.setQueryData(currentUserKey, user)
}

export function useLogin() {
  return useSignIn(login)
}

export function useRegister() {
  return useSignIn(register)
}

export function useLogout() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: logout,
    onSuccess: () => switchUser(queryClient, null),
  })
}

function useSignIn<Input>(signIn: (input: Input) => Promise<CurrentUser>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: signIn,
    onSuccess: (user) => switchUser(queryClient, user),
  })
}
