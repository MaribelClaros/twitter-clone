package com.twitterclone.like;

import com.twitterclone.common.error.NotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class LikeService {

    private final LikeRepository likeRepository;

    LikeService(LikeRepository likeRepository) {
        this.likeRepository = likeRepository;
    }

    /** Idempotent. Returns the tweet's like state after the change. Fails if the tweet does not exist. */
    @Transactional
    LikeResponse like(UUID userId, UUID tweetId) {
        likeRepository.like(userId, tweetId);
        return status(userId, tweetId);
    }

    /** Idempotent. Returns the tweet's like state after the change. Fails if the tweet does not exist. */
    @Transactional
    LikeResponse unlike(UUID userId, UUID tweetId) {
        likeRepository.unlike(userId, tweetId);
        return status(userId, tweetId);
    }

    // Writing first and checking after saves a query: the write is a no-op for a tweet that does not exist
    private LikeResponse status(UUID userId, UUID tweetId) {
        return likeRepository.findStatus(userId, tweetId).orElseThrow(() -> new NotFoundException("Tweet not found."));
    }
}
