import type { ReactNode } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'
import { Avatar } from '../../components/ui/Avatar'
import { BellIcon, HomeIcon, LogoutIcon, SearchIcon, UserIcon } from '../../components/ui/icons'
import { useCurrentUser, useLogout } from '../auth/session'
import { UNREAD_COUNT_CAP } from '../notifications/api'
import { useUnreadCount } from '../notifications/useUnreadCount'
import { LiveEventsProvider } from '../realtime/LiveEventsProvider'
import { SearchBox } from '../search/SearchBox'
import { ThemeButton } from '../theme/ThemeButton'

/**
 * The frame of every signed-in page. Mobile has a bottom bar, tablet an icon sidebar and desktop a sidebar with
 * labels.
 */
export function AppLayout() {
  const { data: user } = useCurrentUser()
  const logout = useLogout()
  // The search page has its own field, so a second one beside it would only compete
  const onSearchPage = useLocation().pathname === '/search'
  const unread = useUnreadCount().data ?? 0

  return (
    <LiveEventsProvider>
      <div className="mx-auto flex min-h-dvh max-w-6xl">
        <aside
          aria-label="Sidebar"
          className="sticky top-0 hidden h-dvh shrink-0 flex-col items-center gap-2 border-r border-line px-2 py-4 sm:flex lg:w-64 lg:items-stretch lg:px-4"
        >
          <p className="mb-4 px-3 text-2xl font-black text-accent" aria-hidden="true">
            <span className="lg:hidden">F</span>
            <span className="hidden lg:inline">Flock</span>
          </p>
          <nav aria-label="Main" className="flex flex-col gap-1">
            <SidebarLink to="/" label="Home" icon={<HomeIcon />} />
            <SidebarLink to="/search" label="Search" icon={<SearchIcon />} />
            <SidebarLink
              to="/notifications"
              label="Notifications"
              icon={<BellIcon />}
              unread={unread}
            />
            {user && <SidebarLink to={`/u/${user.username}`} label="Profile" icon={<UserIcon />} />}
          </nav>
          {user && (
            <div className="mt-auto flex flex-col items-center gap-2 lg:flex-row">
              <Avatar username={user.username} displayName={user.displayName} />
              <div className="hidden min-w-0 flex-1 lg:block">
                <p className="truncate font-semibold">{user.displayName}</p>
                <p className="truncate text-sm text-fg-subtle">@{user.username}</p>
              </div>
              <ThemeButton className="rounded-full p-2 text-fg-muted hover:bg-surface-strong" />
              <button
                type="button"
                onClick={() => logout.mutate()}
                disabled={logout.isPending}
                className="rounded-full p-2 text-fg-muted hover:bg-surface-strong disabled:opacity-50"
                aria-label="Log out"
                title="Log out"
              >
                <LogoutIcon />
              </button>
            </div>
          )}
        </aside>

        <main className="min-w-0 flex-1 pb-16 sm:border-r sm:border-line sm:pb-0">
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
          className="fixed inset-x-0 bottom-0 flex justify-around border-t border-line bg-surface py-2 sm:hidden"
        >
          <BottomLink to="/" label="Home" icon={<HomeIcon />} />
          <BottomLink to="/search" label="Search" icon={<SearchIcon />} />
          <BottomLink
            to="/notifications"
            label="Notifications"
            icon={<BellIcon />}
            unread={unread}
          />
          {user && <BottomLink to={`/u/${user.username}`} label="Profile" icon={<UserIcon />} />}
          <ThemeButton className="flex flex-col items-center p-2 text-fg-muted" />
          <button
            type="button"
            onClick={() => logout.mutate()}
            disabled={logout.isPending}
            className="flex flex-col items-center p-2 text-fg-muted disabled:opacity-50"
            aria-label="Log out"
          >
            <LogoutIcon />
          </button>
        </nav>
      </div>
    </LiveEventsProvider>
  )
}

type NavItemProps = { to: string; label: string; icon: ReactNode; unread?: number }

/** The icon with the count of unread items on it. The count is only seen, the link's name says it for screen readers. */
function IconWithBadge({ icon, unread = 0 }: Pick<NavItemProps, 'icon' | 'unread'>) {
  if (unread === 0) {
    return icon
  }
  return (
    <span className="relative">
      {icon}
      <span
        aria-hidden="true"
        className="absolute -top-1.5 -right-2 min-w-5 rounded-full bg-sky-700 px-1 text-center text-xs leading-5 font-bold text-white"
      >
        {unread >= UNREAD_COUNT_CAP ? '99+' : unread}
      </span>
    </span>
  )
}

/**
 * The link's name with the unread count, such as "Notifications, 3 unread". Given as aria-label because a name built
 * from separate elements gets a space before the comma in browsers, which lay them out as blocks.
 */
function nameWithUnread(label: string, unread = 0): string | undefined {
  if (unread === 0) {
    return undefined
  }
  return `${label}, ${unread >= UNREAD_COUNT_CAP ? 'more than 99' : unread} unread`
}

function SidebarLink({ to, label, icon, unread }: NavItemProps) {
  return (
    <NavLink
      to={to}
      end
      title={label}
      aria-label={nameWithUnread(label, unread)}
      className={({ isActive }) =>
        `flex items-center gap-4 rounded-full p-3 text-lg hover:bg-surface-strong ${isActive ? 'font-bold text-fg' : 'text-fg-soft'}`
      }
    >
      <IconWithBadge icon={icon} unread={unread} />
      {/* Hidden on tablet, but still the link's name for screen readers */}
      <span className="sr-only lg:not-sr-only">{label}</span>
    </NavLink>
  )
}

function BottomLink({ to, label, icon, unread }: NavItemProps) {
  return (
    <NavLink
      to={to}
      end
      aria-label={nameWithUnread(label, unread)}
      className={({ isActive }) =>
        `flex flex-col items-center p-2 ${isActive ? 'text-accent' : 'text-fg-muted'}`
      }
    >
      <IconWithBadge icon={icon} unread={unread} />
      <span className="sr-only">{label}</span>
    </NavLink>
  )
}
