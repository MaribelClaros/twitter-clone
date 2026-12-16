package com.twitterclone.user;

import com.twitterclone.common.error.FieldConflictException;

public class UsernameAlreadyTakenException extends FieldConflictException {

    public UsernameAlreadyTakenException() {
        super("username", "is already taken");
    }
}
