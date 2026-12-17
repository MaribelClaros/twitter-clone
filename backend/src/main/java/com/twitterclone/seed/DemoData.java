package com.twitterclone.seed;

import java.time.Instant;
import java.util.List;

/**
 * Demo content to load into an empty database. Users are referenced by username and tweets by their position in
 * {@link #tweets()}, since ids only exist once PostgreSQL generates them.
 */
record DemoData(List<User> users, List<Tweet> tweets, List<Follow> follows, List<Like> likes) {

    record User(String email, String username, String displayName, String bio, Instant createdAt) {}

    record Tweet(String author, String content, Instant createdAt) {}

    record Follow(String follower, String followee, Instant createdAt) {}

    record Like(String username, int tweetIndex) {}
}
