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
import { useToggleFollow } from './useToggleFollow'

export function ProfilePage() {
  // The route only matches with a username, so it is always there
  const username = useParams().username!
  const profile = useQuery({
    queryKey: profileKey(username),
    queryFn: () => fetchProfile(username),
  })

  if (profile.isPending) {
    return (
      <p role="status" className="p-6 text-center text-slate-500">
        Loading profile…
      </p>
    )
  }
  if (profile.isError) {
    const notFound = profile.error instanceof ApiError && profile.error.status === 404
    return (
      <div role="alert" className="p-6 text-center text-slate-600">
        <p className="font-semibold text-slate-900">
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
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/90 px-4 py-2 backdrop-blur">
        <h1 className="truncate text-xl font-bold text-slate-900">{profile.data.displayName}</h1>
        <p className="text-sm text-slate-500">{countLabel(profile.data.tweetsCount, 'tweet')}</p>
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
    <section aria-label="Profile" className="border-b border-slate-200 px-4 py-4">
      <div className="flex items-start justify-between gap-3">
        <Avatar username={profile.username} displayName={profile.displayName} size="lg" />
        {isMe ? (
          <Link
            to="/settings/profile"
            className="rounded-full border border-slate-300 px-4 py-2 font-semibold text-slate-900 hover:bg-slate-100"
          >
            Edit profile
          </Link>
        ) : (
          <FollowButton profile={profile} />
        )}
      </div>
      <p className="mt-3 text-xl font-bold break-words text-slate-900">{profile.displayName}</p>
      <p className="text-slate-500">@{profile.username}</p>
      {profile.bio && (
        <p className="mt-3 whitespace-pre-wrap break-words text-slate-900">{profile.bio}</p>
      )}
      <p className="mt-3 text-sm text-slate-500">Joined {monthAndYear(profile.createdAt)}</p>
      <p className="mt-2 flex gap-4 text-sm text-slate-500">
        <span>
          <strong className="text-slate-900">{profile.followingCount}</strong> Following
        </span>
        <span>
          <strong className="text-slate-900">{profile.followersCount}</strong>{' '}
          {profile.followersCount === 1 ? 'Follower' : 'Followers'}
        </span>
      </p>
    </section>
  )
}

function FollowButton({ profile }: { profile: Profile }) {
  const toggleFollow = useToggleFollow()
  const following = profile.followedByMe
  return (
    <Button
      variant={following ? 'secondary' : 'primary'}
      onClick={() => toggleFollow.mutate(profile)}
      disabled={toggleFollow.isPending}
      aria-pressed={following}
      aria-label={`Follow @${profile.username}`}
    >
      {following ? 'Following' : 'Follow'}
    </Button>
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
      <p role="status" className="p-6 text-center text-slate-500">
        Loading tweets…
      </p>
    )
  }
  if (tweets.isError) {
    return (
      <div role="alert" className="p-6 text-center text-slate-600">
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
