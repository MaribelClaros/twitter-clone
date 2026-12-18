package com.twitterclone.notification;

import com.twitterclone.realtime.RealtimeEvent.NotificationCreated;
import com.twitterclone.realtime.RealtimePublisher;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records that someone acted on another user, and tells the recipient right away. Called by follow, like and comment, inside
 * their transaction, so the notification exists only if the follow or like does.
 */
@Service
public class NotificationRecorder {

    private final NotificationRepository repository;
    private final RealtimePublisher publisher;

    NotificationRecorder(NotificationRepository repository, RealtimePublisher publisher) {
        this.repository = repository;
        this.publisher = publisher;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void followed(UUID followerId, UUID followeeId) {
        if (repository.recordFollow(followerId, followeeId)) {
            publisher.publish(new NotificationCreated(followeeId));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void commented(UUID userId, UUID commentId) {
        repository
                .recordComment(userId, commentId)
                .ifPresent(author -> publisher.publish(new NotificationCreated(author)));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void liked(UUID userId, UUID tweetId) {
        repository.recordLike(userId, tweetId).ifPresent(author -> publisher.publish(new NotificationCreated(author)));
    }
}
