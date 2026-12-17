package com.twitterclone.user;

/**
 * A user in a list, such as followers or search results. {@code followedByMe} tells whether the viewer follows them, so
 * the list can show the follow button in the right state.
 */
public record UserSummary(String username, String displayName, String bio, boolean followedByMe) {}
