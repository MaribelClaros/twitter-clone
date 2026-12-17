package com.twitterclone.common.error;

/** The request breaks a business rule, for example following yourself. Answered with 400 and the message as detail. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
