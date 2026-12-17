package com.twitterclone.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class UserTest {

    @Test
    void normalizesEmailToLowercase() {
        User user = new User("Ana@Example.COM", "ana", "Ana", "hash");

        assertThat(user.getEmail()).isEqualTo("ana@example.com");
    }

    @Test
    void stripsDisplayName() {
        User user = new User("ana@example.com", "ana", "  Ana  ", "hash");

        assertThat(user.getDisplayName()).isEqualTo("Ana");
    }

    @Test
    void startsWithEmptyBio() {
        User user = new User("ana@example.com", "ana", "Ana", "hash");

        assertThat(user.getBio()).isEmpty();
    }

    @Test
    void rejectsNullEmail() {
        assertThatNullPointerException()
                .isThrownBy(() -> new User(null, "ana", "Ana", "hash"))
                .withMessage("email must not be null");
    }

    @Test
    void rejectsNullUsername() {
        assertThatNullPointerException()
                .isThrownBy(() -> new User("ana@example.com", null, "Ana", "hash"))
                .withMessage("username must not be null");
    }

    @Test
    void rejectsNullDisplayName() {
        assertThatNullPointerException()
                .isThrownBy(() -> new User("ana@example.com", "ana", null, "hash"))
                .withMessage("displayName must not be null");
    }

    @Test
    void rejectsNullPasswordHash() {
        assertThatNullPointerException()
                .isThrownBy(() -> new User("ana@example.com", "ana", "Ana", null))
                .withMessage("passwordHash must not be null");
    }

    @Test
    void changesDisplayNameStripped() {
        User user = new User("ana@example.com", "ana", "Ana", "hash");

        user.changeDisplayName("  Ana B  ");

        assertThat(user.getDisplayName()).isEqualTo("Ana B");
    }

    @Test
    void changesBioStripped() {
        User user = new User("ana@example.com", "ana", "Ana", "hash");

        user.changeBio("  hello  ");

        assertThat(user.getBio()).isEqualTo("hello");
    }

    @Test
    void rejectsChangingToNull() {
        User user = new User("ana@example.com", "ana", "Ana", "hash");

        assertThatNullPointerException().isThrownBy(() -> user.changeDisplayName(null));
        assertThatNullPointerException().isThrownBy(() -> user.changeBio(null));
    }
}
