package com.twitterclone.profile;

import java.time.Instant;

/** A user's public profile. Never includes the email, which only the account owner sees. */
public record ProfileResponse(
        String username,
        String displayName,
        String bio,
        Instant createdAt,
        long followersCount,
        long followingCount,
        long tweetsCount,
        boolean followedByMe) {}
