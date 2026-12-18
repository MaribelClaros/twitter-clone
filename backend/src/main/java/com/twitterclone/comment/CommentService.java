package com.twitterclone.comment;

import com.twitterclone.common.error.ForbiddenException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.common.pagination.Cursor;
import com.twitterclone.common.pagination.CursorPage;
import com.twitterclone.notification.NotificationRecorder;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CommentService {

    private final CommentRepository commentRepository;
    private final NotificationRecorder notifications;

    CommentService(CommentRepository commentRepository, NotificationRecorder notifications) {
        this.commentRepository = commentRepository;
        this.notifications = notifications;
    }

    @Transactional
    CommentResponse create(UUID authorId, UUID tweetId, CreateCommentRequest request) {
        CommentResponse comment = commentRepository
                .create(tweetId, authorId, request.content())
                .orElseThrow(CommentService::tweetNotFound);
        notifications.commented(authorId, comment.id());
        return comment;
    }

    /** The tweet's comments, oldest first, so they read as a conversation. The cursor is null for the first page. */
    @Transactional(readOnly = true)
    CursorPage<CommentResponse> list(UUID tweetId, Cursor after, int size) {
        List<CommentResponse> rows = commentRepository.findPage(tweetId, after, size + 1);
        // An empty page may mean the tweet does not exist, which only then needs a second query
        if (rows.isEmpty() && !commentRepository.tweetExists(tweetId)) {
            throw tweetNotFound();
        }
        return CursorPage.of(rows, size, row -> new Cursor(row.createdAt(), row.id()));
    }

    /** Only the author may delete a comment. Its notification goes with it. */
    @Transactional
    void delete(UUID userId, UUID commentId) {
        UUID authorId = commentRepository
                .findAuthorId(commentId)
                .orElseThrow(() -> new NotFoundException("Comment not found."));
        if (!authorId.equals(userId)) {
            throw new ForbiddenException("You can only delete your own comments.");
        }
        commentRepository.delete(commentId);
    }

    private static NotFoundException tweetNotFound() {
        return new NotFoundException("Tweet not found.");
    }
}
