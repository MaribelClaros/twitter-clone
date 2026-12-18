import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { Link, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { Avatar } from '../../components/ui/Avatar'
import { Button } from '../../components/ui/Button'
import { useCurrentUser } from '../auth/session'
import { monthAndYear } from '../tweets/time'
import { TweetList } from '../tweets/TweetList'
import { fetchProfile, fetchUserTweets, type Profile } from './api'
import { profileKey, userTweetsKey } from './cache'
import { FollowButton } from './FollowButton'

export function ProfilePage() {
  // The route only matches with a username, so it is always there
  const username = useParams().username!
  const profile = useQuery({
    queryKey: profileKey(username),
    queryFn: () => fetchProfile(username),
  })

  if (profile.isPending) {
    return (
      <p role="status" className="p-6 text-center text-fg-subtle">
        Loading profile…
      </p>
    )
  }
  if (profile.isError) {
    const notFound = profile.error instanceof ApiError && profile.error.status === 404
    return (
      <div role="alert" className="p-6 text-center text-fg-muted">
        <p className="font-semibold text-fg">
          {notFound ? 'This account does not exist' : 'Could not load this profile.'}
        </p>
        {notFound ? (
          <p className="mt-1">Try searching for another.</p>
        ) : (
          <Button variant="secondary" className="mt-3" onClick={() => profile.refetch()}>
            Try again
          </Button>
        )}
      </div>
    )
  }
  return (
    <>
      <header className="sticky top-0 z-10 border-b border-line bg-surface/90 px-4 py-2 backdrop-blur">
        <h1 className="truncate text-xl font-bold text-fg">{profile.data.displayName}</h1>
        <p className="text-sm text-fg-subtle">{countLabel(profile.data.tweetsCount, 'tweet')}</p>
      </header>
      <ProfileHeader profile={profile.data} />
      <UserTweets username={profile.data.username} />
    </>
  )
}

function ProfileHeader({ profile }: { profile: Profile }) {
  const { data: me } = useCurrentUser()
  const isMe = me?.username.toLowerCase() === profile.username.toLowerCase()

  return (
    <section aria-label="Profile" className="border-b border-line px-4 py-4">
      <div className="flex items-start justify-between gap-3">
        <Avatar username={profile.username} displayName={profile.displayName} size="lg" />
        {isMe ? (
          <Link
            to="/settings/profile"
            className="rounded-full border border-line-strong px-4 py-2 font-semibold text-fg hover:bg-surface-strong"
          >
            Edit profile
          </Link>
        ) : (
          <FollowButton target={profile} />
        )}
      </div>
      <p className="mt-3 text-xl font-bold break-words text-fg">{profile.displayName}</p>
      <p className="text-fg-subtle">@{profile.username}</p>
      {profile.bio && <p className="mt-3 whitespace-pre-wrap break-words text-fg">{profile.bio}</p>}
      <p className="mt-3 text-sm text-fg-subtle">Joined {monthAndYear(profile.createdAt)}</p>
      <p className="mt-2 flex gap-4 text-sm text-fg-subtle">
        <Link to={`/u/${profile.username}/following`} className="hover:underline">
          <strong className="text-fg">{profile.followingCount}</strong> Following
        </Link>
        <Link to={`/u/${profile.username}/followers`} className="hover:underline">
          <strong className="text-fg">{profile.followersCount}</strong>{' '}
          {profile.followersCount === 1 ? 'Follower' : 'Followers'}
        </Link>
      </p>
    </section>
  )
}

function UserTweets({ username }: { username: string }) {
  const tweets = useInfiniteQuery({
    queryKey: userTweetsKey(username),
    queryFn: ({ pageParam }) => fetchUserTweets(username, pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (lastPage) => lastPage.nextCursor,
  })

  if (tweets.isPending) {
    return (
      <p role="status" className="p-6 text-center text-fg-subtle">
        Loading tweets…
      </p>
    )
  }
  if (tweets.isError) {
    return (
      <div role="alert" className="p-6 text-center text-fg-muted">
        <p>Could not load these tweets.</p>
        <Button variant="secondary" className="mt-3" onClick={() => tweets.refetch()}>
          Try again
        </Button>
      </div>
    )
  }
  return (
    <TweetList
      pages={tweets.data.pages}
      hasNextPage={tweets.hasNextPage}
      isFetchingNextPage={tweets.isFetchingNextPage}
      fetchNextPage={() => tweets.fetchNextPage()}
      emptyMessage={`@${username} has not posted yet.`}
    />
  )
}

function countLabel(count: number, noun: string): string {
  return `${count} ${count === 1 ? noun : `${noun}s`}`
}
