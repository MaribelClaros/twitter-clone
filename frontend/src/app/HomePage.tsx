import { Button } from '../components/ui/Button'
import { useCurrentUser, useLogout } from '../features/auth/session'

// Placeholder until the timeline stage replaces it with the real home
export function HomePage() {
  const { data: user } = useCurrentUser()
  const logout = useLogout()
  return (
    <main className="mx-auto max-w-xl px-4 py-10">
      <h1 className="text-2xl font-bold text-slate-900">Home</h1>
      <p className="mt-2 text-slate-600">
        Signed in as <span className="font-semibold">@{user?.username}</span>
      </p>
      <Button
        variant="secondary"
        className="mt-6"
        onClick={() => logout.mutate()}
        disabled={logout.isPending}
      >
        Log out
      </Button>
    </main>
  )
}
