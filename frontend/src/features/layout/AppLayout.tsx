import type { ReactNode } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'
import { Avatar } from '../../components/ui/Avatar'
import { HomeIcon, LogoutIcon, SearchIcon, UserIcon } from '../../components/ui/icons'
import { useCurrentUser, useLogout } from '../auth/session'
import { SearchBox } from '../search/SearchBox'

/**
 * The frame of every signed-in page. Mobile has a bottom bar, tablet an icon sidebar and desktop a sidebar with
 * labels.
 */
export function AppLayout() {
  const { data: user } = useCurrentUser()
  const logout = useLogout()
  // The search page has its own field, so a second one beside it would only compete
  const onSearchPage = useLocation().pathname === '/search'

  return (
    <div className="mx-auto flex min-h-dvh max-w-6xl">
      <aside
        aria-label="Sidebar"
        className="sticky top-0 hidden h-dvh shrink-0 flex-col items-center gap-2 border-r border-slate-200 px-2 py-4 sm:flex lg:w-64 lg:items-stretch lg:px-4"
      >
        <p className="mb-4 px-3 text-2xl font-black text-sky-500" aria-hidden="true">
          <span className="lg:hidden">F</span>
          <span className="hidden lg:inline">Flock</span>
        </p>
        <nav aria-label="Main" className="flex flex-col gap-1">
          <SidebarLink to="/" label="Home" icon={<HomeIcon />} />
          <SidebarLink to="/search" label="Search" icon={<SearchIcon />} />
          {user && <SidebarLink to={`/u/${user.username}`} label="Profile" icon={<UserIcon />} />}
        </nav>
        {user && (
          <div className="mt-auto flex flex-col items-center gap-2 lg:flex-row">
            <Avatar username={user.username} displayName={user.displayName} />
            <div className="hidden min-w-0 flex-1 lg:block">
              <p className="truncate font-semibold">{user.displayName}</p>
              <p className="truncate text-sm text-slate-500">@{user.username}</p>
            </div>
            <button
              type="button"
              onClick={() => logout.mutate()}
              disabled={logout.isPending}
              className="rounded-full p-2 text-slate-600 hover:bg-slate-100 disabled:opacity-50"
              aria-label="Log out"
              title="Log out"
            >
              <LogoutIcon />
            </button>
          </div>
        )}
      </aside>

      <main className="min-w-0 flex-1 pb-16 sm:border-r sm:border-slate-200 sm:pb-0">
        <Outlet />
      </main>

      <aside aria-label="Search" className="hidden w-80 shrink-0 px-6 py-3 lg:block">
        {!onSearchPage && (
          <div className="sticky top-3">
            <SearchBox />
          </div>
        )}
      </aside>

      <nav
        aria-label="Main"
        className="fixed inset-x-0 bottom-0 flex justify-around border-t border-slate-200 bg-white py-2 sm:hidden"
      >
        <BottomLink to="/" label="Home" icon={<HomeIcon />} />
        <BottomLink to="/search" label="Search" icon={<SearchIcon />} />
        {user && <BottomLink to={`/u/${user.username}`} label="Profile" icon={<UserIcon />} />}
        <button
          type="button"
          onClick={() => logout.mutate()}
          disabled={logout.isPending}
          className="flex flex-col items-center p-2 text-slate-600 disabled:opacity-50"
          aria-label="Log out"
        >
          <LogoutIcon />
        </button>
      </nav>
    </div>
  )
}

function SidebarLink({ to, label, icon }: { to: string; label: string; icon: ReactNode }) {
  return (
    <NavLink
      to={to}
      end
      title={label}
      className={({ isActive }) =>
        `flex items-center gap-4 rounded-full p-3 text-lg hover:bg-slate-100 ${isActive ? 'font-bold text-slate-900' : 'text-slate-700'}`
      }
    >
      {icon}
      {/* Hidden on tablet, but still the link's name for screen readers */}
      <span className="sr-only lg:not-sr-only">{label}</span>
    </NavLink>
  )
}

function BottomLink({ to, label, icon }: { to: string; label: string; icon: ReactNode }) {
  return (
    <NavLink
      to={to}
      end
      className={({ isActive }) =>
        `flex flex-col items-center p-2 ${isActive ? 'text-sky-500' : 'text-slate-600'}`
      }
    >
      {icon}
      <span className="sr-only">{label}</span>
    </NavLink>
  )
}
