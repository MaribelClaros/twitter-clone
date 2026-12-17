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

    @DeleteMapping("/tweets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        tweetService.delete(user.id(), id);
    }

    @GetMapping("/users/{username}/tweets")
    CursorPage<TweetResponse> listByAuthor(
            @PathVariable String username,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return tweetService.listByAuthor(username, cursor == null ? null : Cursor.decode(cursor), size);
    }
}
