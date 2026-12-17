package com.twitterclone.common.pagination;

/** The cursor sent by the client was not produced by {@link Cursor#encode()}. Answered with 400. */
public class InvalidCursorException extends RuntimeException {

    public InvalidCursorException() {
        super("is invalid");
    }
}
