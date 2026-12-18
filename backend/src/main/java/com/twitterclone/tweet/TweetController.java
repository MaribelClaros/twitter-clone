package com.twitterclone.tweet;

import com.twitterclone.auth.AuthenticatedUser;
import com.twitterclone.common.pagination.Cursor;
import com.twitterclone.common.pagination.CursorPage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class TweetController {

    private final TweetService tweetService;

    TweetController(TweetService tweetService) {
        this.tweetService = tweetService;
    }

    @PostMapping("/tweets")
    @ResponseStatus(HttpStatus.CREATED)
    TweetResponse create(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody CreateTweetRequest body) {
        return tweetService.create(user.id(), body);
    }

    @GetMapping("/tweets/{id}")
    TweetResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        return tweetService.get(user.id(), id);
    }

    @DeleteMapping("/tweets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        tweetService.delete(user.id(), id);
    }

    @GetMapping("/users/{username}/tweets")
    CursorPage<TweetResponse> listByAuthor(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String username,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = CursorPage.DEFAULT_SIZE) @Min(1) @Max(CursorPage.MAX_SIZE) int size) {
        return tweetService.listByAuthor(user.id(), username, decode(cursor), size);
    }

    @GetMapping("/timeline")
    CursorPage<TweetResponse> timeline(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = CursorPage.DEFAULT_SIZE) @Min(1) @Max(CursorPage.MAX_SIZE) int size) {
        return tweetService.timeline(user.id(), decode(cursor), size);
    }

    private static Cursor decode(String cursor) {
        return cursor == null ? null : Cursor.decode(cursor);
    }
}
