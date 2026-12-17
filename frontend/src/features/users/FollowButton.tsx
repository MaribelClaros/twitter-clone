import { Button } from '../../components/ui/Button'
import type { FollowTarget } from './api'
import { useToggleFollow } from './useToggleFollow'

/** A toggle: its name stays "Follow @user" and aria-pressed says whether the viewer follows them. */
export function FollowButton({
  target,
  size = 'md',
}: {
  target: FollowTarget
  size?: 'sm' | 'md'
}) {
  const toggleFollow = useToggleFollow()
  const following = target.followedByMe
  return (
    <Button
      variant={following ? 'secondary' : 'primary'}
      onClick={() => toggleFollow.mutate(target)}
      disabled={toggleFollow.isPending}
      aria-pressed={following}
      aria-label={`Follow @${target.username}`}
      size={size}
      className="shrink-0"
    >
      {following ? 'Following' : 'Follow'}
    </Button>
  )
}
