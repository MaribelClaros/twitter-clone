import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { Link, NavLink, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { Button } from '../../components/ui/Button'
import { BackIcon } from '../../components/ui/icons'
import { fetchFollowList, fetchProfile, type FollowList } from './api'
import { followListKey, profileKey } from './cache'
import { UserList } from './UserList'

const TITLES: Record<FollowList, string> = { followers: 'Followers', following: 'Following' }

/** Who follows a user or whom they follow, newest follow first. */
export function FollowListPage({ list }: { list: FollowList }) {
  // The route only matches with a username, so it is always there
  const username = useParams().username!
  // Usually cached from the profile just visited, so the header shows at once
  const profile = useQuery({
    queryKey: profileKey(username),
    queryFn: () => fetchProfile(username),
  })
  const users = useInfiniteQuery({
    queryKey: followListKey(username, list),
    queryFn: ({ pageParam }) => fetchFollowList(username, list, pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (lastPage) => lastPage.nextCursor,
  })
  const name = profile.data?.username ?? username

  return (
    <>
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/90 backdrop-blur">
        <div className="flex items-center gap-4 px-4 py-2">
          <Link
            to={`/u/${name}`}
            className="rounded-full p-2 text-slate-700 hover:bg-slate-100"
            aria-label={`Back to @${name}`}
          >
            <BackIcon />
          </Link>
          <div className="min-w-0">
            <h1 className="truncate text-xl font-bold text-slate-900">
              {profile.data?.displayName ?? `@${username}`}
            </h1>
            <p className="truncate text-sm text-slate-500">@{name}</p>
          </div>
        </div>
        <nav aria-label="Connections" className="flex">
          {(['followers', 'following'] as const).map((tab) => (
            <NavLink
              key={tab}
              to={`/u/${name}/${tab}`}
              className={({ isActive }) =>
                `flex-1 border-b-2 py-3 text-center font-semibold hover:bg-slate-50 ${isActive ? 'border-sky-500 text-slate-900' : 'border-transparent text-slate-500'}`
              }
            >
              {TITLES[tab]}
            </NavLink>
          ))}
        </nav>
      </header>

      {users.isPending ? (
        <p role="status" className="p-6 text-center text-slate-500">
          Loading…
        </p>
      ) : users.isError ? (
        users.error instanceof ApiError && users.error.status === 404 ? (
          <p role="alert" className="p-6 text-center font-semibold text-slate-900">
            This account does not exist
          </p>
        ) : (
          <div role="alert" className="p-6 text-center text-slate-600">
            <p>Could not load this list.</p>
            <Button variant="secondary" className="mt-3" onClick={() => users.refetch()}>
              Try again
            </Button>
          </div>
        )
      ) : (
        <UserList
          label={TITLES[list]}
          users={users.data.pages.flatMap((page) => page.items)}
          loadMore={{
            hasNextPage: users.hasNextPage,
            isFetchingNextPage: users.isFetchingNextPage,
            fetchNextPage: () => users.fetchNextPage(),
          }}
          emptyMessage={
            list === 'followers'
              ? `@${name} has no followers yet.`
              : `@${name} does not follow anyone yet.`
          }
        />
      )}
    </>
  )
}
