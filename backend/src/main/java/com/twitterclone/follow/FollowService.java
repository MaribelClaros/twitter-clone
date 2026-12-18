package com.twitterclone.follow;

import com.twitterclone.common.error.BadRequestException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.common.pagination.Cursor;
import com.twitterclone.common.pagination.CursorPage;
import com.twitterclone.follow.FollowQueryRepository.FollowRow;
import com.twitterclone.notification.NotificationRecorder;
import com.twitterclone.user.UserRepository;
import com.twitterclone.user.UserSummary;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class FollowService {

    private final FollowRepository followRepository;
    private final FollowQueryRepository followQueryRepository;
    private final UserRepository userRepository;
    private final NotificationRecorder notifications;

    FollowService(
            FollowRepository followRepository,
            FollowQueryRepository followQueryRepository,
            UserRepository userRepository,
            NotificationRecorder notifications) {
        this.followRepository = followRepository;
        this.followQueryRepository = followQueryRepository;
        this.userRepository = userRepository;
        this.notifications = notifications;
    }

    /** Idempotent. Fails if the user does not exist or is the follower themself. */
    @Transactional
    void follow(UUID followerId, String username) {
        UUID followeeId = findUserId(username);
        if (followeeId.equals(followerId)) {
            throw new BadRequestException("You cannot follow yourself.");
        }
        followRepository.follow(followerId, followeeId);
        notifications.followed(followerId, followeeId);
    }

    /** Idempotent. Fails only if the user does not exist. */
    @Transactional
    void unfollow(UUID followerId, String username) {
        followRepository.unfollow(followerId, findUserId(username));
    }

    /** Who follows the user, newest follow first. The cursor is null for the first page. */
    @Transactional(readOnly = true)
    CursorPage<UserSummary> followers(UUID viewerId, String username, Cursor after, int size) {
        List<FollowRow> rows = followQueryRepository.findFollowers(findUserId(username), viewerId, after, size + 1);
        return CursorPage.of(rows, size, FollowRow::cursor).map(FollowRow::user);
    }

    /** Who the user follows, newest follow first. The cursor is null for the first page. */
    @Transactional(readOnly = true)
    CursorPage<UserSummary> following(UUID viewerId, String username, Cursor after, int size) {
        List<FollowRow> rows = followQueryRepository.findFollowing(findUserId(username), viewerId, after, size + 1);
        return CursorPage.of(rows, size, FollowRow::cursor).map(FollowRow::user);
    }

    private UUID findUserId(String username) {
        return userRepository.findIdByUsername(username).orElseThrow(() -> new NotFoundException("User not found."));
    }
}
