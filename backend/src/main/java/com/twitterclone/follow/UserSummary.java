package com.twitterclone.follow;

/**
 * A user in the followers or following list. {@code followedByMe} tells whether the viewer follows them, so the list
 * can show the follow button in the right state.
 */
public record UserSummary(String username, String displayName, String bio, boolean followedByMe) {}
