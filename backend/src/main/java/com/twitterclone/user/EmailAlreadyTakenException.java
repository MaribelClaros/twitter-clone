package com.twitterclone.user;

import com.twitterclone.common.error.FieldConflictException;

public class EmailAlreadyTakenException extends FieldConflictException {

    public EmailAlreadyTakenException() {
        super("email", "is already registered");
    }
}
