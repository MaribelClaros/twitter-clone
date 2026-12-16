package com.twitterclone.common.error;

/** The user is authenticated but may not act on the resource. Answered with 403 and the message as detail. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
