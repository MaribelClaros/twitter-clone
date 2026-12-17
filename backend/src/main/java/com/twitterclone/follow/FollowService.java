package com.twitterclone.follow;

import com.twitterclone.common.error.BadRequestException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.user.UserRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class FollowService {

    private final FollowRepository followRepository;
    private final UserRepository userRepository;

    FollowService(FollowRepository followRepository, UserRepository userRepository) {
        this.followRepository = followRepository;
        this.userRepository = userRepository;
    }

    /** Idempotent. Fails if the user does not exist or is the follower themself. */
    @Transactional
    void follow(UUID followerId, String username) {
        UUID followeeId = findUserId(username);
        if (followeeId.equals(followerId)) {
            throw new BadRequestException("You cannot follow yourself.");
        }
        followRepository.follow(followerId, followeeId);
    }

    /** Idempotent. Fails only if the user does not exist. */
    @Transactional
    void unfollow(UUID followerId, String username) {
        followRepository.unfollow(followerId, findUserId(username));
    }

    private UUID findUserId(String username) {
        return userRepository.findIdByUsername(username).orElseThrow(() -> new NotFoundException("User not found."));
    }
}
