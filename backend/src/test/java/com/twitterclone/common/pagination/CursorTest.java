package com.twitterclone.common.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CursorTest {

    private static final Cursor CURSOR = new Cursor(
            Instant.parse("2026-12-16T23:45:20.625770Z"), UUID.fromString("01a2813f-04f8-75ca-9f43-13f8fa6ef68d"));

    @Test
    void decodesWhatItEncodesKeepingMicroseconds() {
        assertThat(Cursor.decode(CURSOR.encode())).isEqualTo(CURSOR);
    }

    @Test
    void keepsTimesBeforeTheEpoch() {
        Cursor cursor = new Cursor(Instant.parse("1969-07-20T20:17:40.000001Z"), UUID.randomUUID());

        assertThat(Cursor.decode(cursor.encode())).isEqualTo(cursor);
    }

    @Test
    void encodesAsUrlSafeTextWithoutPadding() {
        assertThat(CURSOR.encode()).matches("[A-Za-z0-9_-]{32}");
    }

    @ParameterizedTest
    // Empty, not base64, standard alphabet instead of URL-safe, and valid base64 of the wrong length
    @ValueSource(strings = {"", "not a cursor!", "AZqBPwT4dcqfQxP4+m72jQ/=", "YWJj"})
    void rejectsAnythingItDidNotEncode(String value) {
        assertThatThrownBy(() -> Cursor.decode(value)).isInstanceOf(InvalidCursorException.class);
    }

    @Test
    void rejectsOneByteTooMany() {
        byte[] bytes = ByteBuffer.allocate(25).array();

        assertThatThrownBy(() -> Cursor.decode(Base64.getUrlEncoder().encodeToString(bytes)))
                .isInstanceOf(InvalidCursorException.class);
    }
}
