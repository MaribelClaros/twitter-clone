package com.twitterclone.like;

/** The like state of a tweet for the user who asks. */
public record LikeResponse(long likeCount, boolean likedByMe) {}
