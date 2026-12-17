package com.twitterclone.tweet;

import com.twitterclone.user.User;
import java.time.Instant;
import java.util.UUID;

public record TweetResponse(
        UUID id, String content, Instant createdAt, Author author, long likeCount, boolean likedByMe) {

    public record Author(String username, String displayName) {

        static Author from(User user) {
            return new Author(user.getUsername(), user.getDisplayName());
        }
    }

    /** A tweet that was just created, so nobody has liked it yet. */
    static TweetResponse ofNew(Tweet tweet) {
        return new TweetResponse(
                tweet.getId(), tweet.getContent(), tweet.getCreatedAt(), Author.from(tweet.getAuthor()), 0, false);
    }
}
