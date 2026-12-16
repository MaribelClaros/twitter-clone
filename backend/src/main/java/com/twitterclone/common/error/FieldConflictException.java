package com.twitterclone.common.error;

/** A request conflicts with existing data on one field, for example a value that must be unique. Mapped to 409. */
public abstract class FieldConflictException extends RuntimeException {

    private final String field;

    protected FieldConflictException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
