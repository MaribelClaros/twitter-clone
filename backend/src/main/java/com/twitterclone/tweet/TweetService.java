package com.twitterclone.tweet;

import com.twitterclone.common.error.ForbiddenException;
import com.twitterclone.common.error.NotFoundException;
import com.twitterclone.common.pagination.Cursor;
import com.twitterclone.common.pagination.CursorPage;
import com.twitterclone.realtime.RealtimeEvent.TweetPosted;
import com.twitterclone.realtime.RealtimePublisher;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class TweetService {

    private final TweetRepository tweetRepository;
    private final TweetQueryRepository tweetQueryRepository;
    private final UserRepository userRepository;
    private final RealtimePublisher realtime;

    TweetService(
            TweetRepository tweetRepository,
            TweetQueryRepository tweetQueryRepository,
            UserRepository userRepository,
            RealtimePublisher realtime) {
        this.tweetRepository = tweetRepository;
        this.tweetQueryRepository = tweetQueryRepository;
        this.userRepository = userRepository;
        this.realtime = realtime;
    }

    @Transactional
    TweetResponse create(UUID authorId, CreateTweetRequest request) {
        User author = userRepository
                .findById(authorId)
                .orElseThrow(() -> new InsufficientAuthenticationException("The session's user no longer exists"));
        // Flushing runs the insert now, so the creation time set by the database is available for the response
        Tweet tweet = tweetRepository.saveAndFlush(new Tweet(author, request.content()));
        realtime.publish(new TweetPosted(authorId));
        return TweetResponse.ofNew(tweet);
    }

    @Transactional(readOnly = true)
    TweetResponse get(UUID viewerId, UUID tweetId) {
        return tweetQueryRepository
                .findById(tweetId, viewerId)
                .orElseThrow(() -> new NotFoundException("Tweet not found."));
    }

    /** The user's tweets, newest first, with the like state for the viewer. The cursor is null for the first page. */
    @Transactional(readOnly = true)
    CursorPage<TweetResponse> listByAuthor(UUID viewerId, String username, Cursor after, int size) {
        UUID authorId =
                userRepository.findIdByUsername(username).orElseThrow(() -> new NotFoundException("User not found."));
        List<TweetResponse> rows = tweetQueryRepository.findByAuthor(authorId, viewerId, after, size + 1);
        return CursorPage.of(rows, size, TweetService::cursorOf);
    }

    /** The user's own tweets and those of the users they follow, newest first. The cursor is null for the first page. */
    @Transactional(readOnly = true)
    CursorPage<TweetResponse> timeline(UUID userId, Cursor after, int size) {
        List<TweetResponse> rows = tweetQueryRepository.findTimeline(userId, after, size + 1);
        return CursorPage.of(rows, size, TweetService::cursorOf);
    }

    @Transactional
    void delete(UUID userId, UUID tweetId) {
        Tweet tweet = tweetRepository.findById(tweetId).orElseThrow(() -> new NotFoundException("Tweet not found."));
        if (!tweet.getAuthor().getId().equals(userId)) {
            throw new ForbiddenException("You can only delete your own tweets.");
        }
        tweetRepository.delete(tweet);
    }

    private static Cursor cursorOf(TweetResponse tweet) {
        return new Cursor(tweet.createdAt(), tweet.id());
    }
}
