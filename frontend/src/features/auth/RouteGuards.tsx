import { Navigate, Outlet, useLocation } from 'react-router'
import { useCurrentUser } from './session'

/** Renders its routes only with a session. Otherwise goes to login, which returns here afterwards. */
export function RequireAuth() {
  const { data: user, isPending, isError } = useCurrentUser()
  const location = useLocation()
  if (isPending) {
    return <FullPageMessage text="Loading…" />
  }
  if (isError) {
    return <FullPageMessage text="Could not reach the server. Reload the page to try again." />
  }
  if (user === null) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  }
  return <Outlet />
}

/**
 * Login and register make no sense with a session. A signed-in user, including one who just logged in, goes back to
 * the page that sent them to login, or home.
 */
export function RequireGuest() {
  const { data: user, isPending } = useCurrentUser()
  const location = useLocation()
  if (isPending) {
    return <FullPageMessage text="Loading…" />
  }
  if (user) {
    return <Navigate to={returnPath(location.state)} replace />
  }
  return <Outlet />
}

// Only paths inside the app, so a crafted link cannot send the user to another site after login. Browsers read both
// //host and /\host as another site.
function returnPath(state: unknown): string {
  const from = (state as { from?: unknown } | null)?.from
  return typeof from === 'string' && /^\/(?![/\\])/.test(from) ? from : '/'
}

function FullPageMessage({ text }: { text: string }) {
  return (
    <main className="flex min-h-dvh items-center justify-center text-slate-500" role="status">
      {text}
    </main>
  )
}
