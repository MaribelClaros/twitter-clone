import { useInfiniteQuery } from '@tanstack/react-query'
import type { CursorPage } from '../../api/pagination'
import { Button } from '../../components/ui/Button'
import { LoadMore } from '../../components/ui/LoadMore'
import { useCurrentUser } from '../auth/session'
import { ComposeForm } from '../tweets/ComposeForm'
import { fetchComments, type Comment } from './api'
import { commentsKey } from './cache'
import { CommentCard } from './CommentCard'
import { useCreateComment } from './useCreateComment'

/** The box to comment on a tweet and its comments, oldest first so they read as a conversation. */
export function Comments({ tweetId }: { tweetId: string }) {
  const { data: me } = useCurrentUser()
  const post = useCreateComment(tweetId)
  const comments = useInfiniteQuery({
    queryKey: commentsKey(tweetId),
    queryFn: ({ pageParam }) => fetchComments(tweetId, pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (lastPage) => lastPage.nextCursor,
  })

  return (
    <section aria-label="Comments">
      {me && (
        <ComposeForm
          author={me}
          label="Write a comment"
          submitLabel="Comment"
          pendingLabel="Commenting…"
          failureMessage="Could not comment. Try again."
          rows={2}
          isPending={post.isPending}
          error={post.error}
          onSubmit={(content, clear) => post.mutate(content, { onSuccess: clear })}
        />
      )}
      {comments.isPending ? (
        <p role="status" className="p-6 text-center text-fg-subtle">
          Loading comments…
        </p>
      ) : comments.isError ? (
        <div role="alert" className="p-6 text-center text-fg-muted">
          <p>Could not load the comments.</p>
          <Button variant="secondary" className="mt-3" onClick={() => comments.refetch()}>
            Try again
          </Button>
        </div>
      ) : (
        <CommentList
          tweetId={tweetId}
          pages={comments.data.pages}
          hasNextPage={comments.hasNextPage}
          isFetchingNextPage={comments.isFetchingNextPage}
          fetchNextPage={() => comments.fetchNextPage()}
        />
      )}
    </section>
  )
}

type CommentListProps = {
  tweetId: string
  pages: CursorPage<Comment>[]
  hasNextPage: boolean
  isFetchingNextPage: boolean
  fetchNextPage: () => void
}

function CommentList({ tweetId, pages, ...loadMore }: CommentListProps) {
  const comments = pages.flatMap((page) => page.items)

  if (comments.length === 0) {
    return (
      <p className="p-6 text-center text-fg-subtle">No comments yet. Be the first to comment.</p>
    )
  }

  return (
    <>
      <ul aria-label="Comments">
        {comments.map((comment) => (
          <li key={comment.id}>
            <CommentCard comment={comment} tweetId={tweetId} />
          </li>
        ))}
      </ul>
      <LoadMore {...loadMore} />
    </>
  )
}
