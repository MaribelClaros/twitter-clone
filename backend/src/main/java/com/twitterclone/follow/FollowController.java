package com.twitterclone.follow;

import com.twitterclone.auth.AuthenticatedUser;
import com.twitterclone.common.pagination.Cursor;
import com.twitterclone.common.pagination.CursorPage;
import com.twitterclone.user.UserSummary;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/{username}")
class FollowController {

    private final FollowService followService;

    FollowController(FollowService followService) {
        this.followService = followService;
    }

    // PUT and DELETE because both are idempotent: repeating a request leaves the same state
    @PutMapping("/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void follow(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
        followService.follow(user.id(), username);
    }

    @DeleteMapping("/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfollow(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
        followService.unfollow(user.id(), username);
    }

    @GetMapping("/followers")
    CursorPage<UserSummary> followers(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String username,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = CursorPage.DEFAULT_SIZE) @Min(1) @Max(CursorPage.MAX_SIZE) int size) {
        return followService.followers(user.id(), username, decode(cursor), size);
    }

    @GetMapping("/following")
    CursorPage<UserSummary> following(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String username,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = CursorPage.DEFAULT_SIZE) @Min(1) @Max(CursorPage.MAX_SIZE) int size) {
        return followService.following(user.id(), username, decode(cursor), size);
    }

    private static Cursor decode(String cursor) {
        return cursor == null ? null : Cursor.decode(cursor);
    }
}
