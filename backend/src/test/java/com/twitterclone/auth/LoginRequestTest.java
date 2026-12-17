package com.twitterclone.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LoginRequestTest {

    @Test
    void toStringHidesThePassword() {
        String text = new LoginRequest("ana@example.com", "correct-horse").toString();

        assertThat(text).contains("ana@example.com").doesNotContain("correct-horse");
    }
}
