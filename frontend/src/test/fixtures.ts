import type { Comment } from '../features/comments/api'
import type { Notification } from '../features/notifications/api'
import type { Tweet } from '../features/tweets/api'
import type { Profile, UserSummary } from '../features/users/api'

let sequence = 0

/** A tweet with sensible defaults. Each call gets a new id and an older date, so lists come out newest first. */
export function makeTweet(overrides: Partial<Tweet> = {}): Tweet {
  sequence += 1
  return {
    id: `0193d2a0-0000-7000-8000-${String(sequence).padStart(12, '0')}`,
    content: `Tweet ${sequence}`,
    createdAt: new Date(Date.now() - sequence * 60_000).toISOString(),
    author: { username: 'bob', displayName: 'Bob' },
    likeCount: 0,
    likedByMe: false,
    commentCount: 0,
    ...overrides,
  }
}

/** A profile with sensible defaults. */
export function makeProfile(overrides: Partial<Profile> = {}): Profile {
  return {
    username: 'bob',
    displayName: 'Bob',
    bio: '',
    createdAt: '2026-03-01T12:00:00Z',
    followersCount: 0,
    followingCount: 0,
    tweetsCount: 0,
    followedByMe: false,
    ...overrides,
  }
}

/** A user as lists show it. */
export function makeUser(username: string, overrides: Partial<UserSummary> = {}): UserSummary {
  return {
    username,
    displayName: username.toUpperCase(),
    bio: '',
    followedByMe: false,
    ...overrides,
  }
}

/** A notification with sensible defaults. Each call gets a new id and an older date, so lists come out newest first. */
export function makeNotification(overrides: Partial<Notification> = {}): Notification {
  sequence += 1
  return {
    id: `0193d2a0-0000-7000-9000-${String(sequence).padStart(12, '0')}`,
    type: 'follow',
    actor: { username: 'bob', displayName: 'Bob' },
    tweet: null,
    comment: null,
    createdAt: new Date(Date.now() - sequence * 60_000).toISOString(),
    read: false,
    ...overrides,
  }
}

/** A comment with sensible defaults. Each call gets a new id and a newer date, so lists come out oldest first. */
export function makeComment(overrides: Partial<Comment> = {}): Comment {
  sequence += 1
  return {
    id: `0193d2a0-0000-7000-a000-${String(sequence).padStart(12, '0')}`,
    content: `Comment ${sequence}`,
    createdAt: new Date(Date.now() - 3_600_000 + sequence * 1_000).toISOString(),
    author: { username: 'bob', displayName: 'Bob' },
    ...overrides,
  }
}
