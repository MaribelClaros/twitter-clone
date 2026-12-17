package com.twitterclone.like;

import com.twitterclone.auth.AuthenticatedUser;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** PUT and DELETE because both are idempotent. Both return the new state, so the client can correct its optimistic update. */
@RestController
@RequestMapping("/api/tweets/{tweetId}/like")
class LikeController {

    private final LikeService likeService;

    LikeController(LikeService likeService) {
        this.likeService = likeService;
    }

    @PutMapping
    LikeResponse like(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID tweetId) {
        return likeService.like(user.id(), tweetId);
    }

    @DeleteMapping
    LikeResponse unlike(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID tweetId) {
        return likeService.unlike(user.id(), tweetId);
    }
}
