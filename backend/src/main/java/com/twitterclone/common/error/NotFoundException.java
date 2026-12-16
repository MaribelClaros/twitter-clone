package com.twitterclone.common.error;

/** The requested resource does not exist. Answered with 404 and the message as detail. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
