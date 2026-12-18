package com.twitterclone.notification;

import com.twitterclone.common.pagination.Cursor;
import com.twitterclone.common.pagination.CursorPage;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class NotificationService {

    private final NotificationQueryRepository repository;

    NotificationService(NotificationQueryRepository repository) {
        this.repository = repository;
    }

    /** The user's notifications, newest first. The cursor is null for the first page. */
    @Transactional(readOnly = true)
    CursorPage<NotificationResponse> list(UUID userId, Cursor after, int size) {
        List<NotificationResponse> rows = repository.findPage(userId, after, size + 1);
        return CursorPage.of(rows, size, row -> new Cursor(row.createdAt(), row.id()));
    }

    @Transactional(readOnly = true)
    UnreadCountResponse unreadCount(UUID userId) {
        return new UnreadCountResponse(repository.countUnread(userId));
    }

    @Transactional
    void markRead(UUID userId, MarkReadRequest request) {
        repository.markReadUpTo(userId, request.upToId());
    }
}
