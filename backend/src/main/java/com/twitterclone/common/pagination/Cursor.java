package com.twitterclone.common.pagination;

import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Objects;
import java.util.UUID;

/**
 * Position in a list ordered by creation time and id, newest or oldest first. The next page starts right after it.
 * Clients get it as an opaque URL-safe string and send it back unchanged.
 */
public record Cursor(Instant createdAt, UUID id) {

    // Creation time in microseconds since the epoch, the precision PostgreSQL stores, then the 16 bytes of the id
    private static final int ENCODED_BYTES = Long.BYTES + 2 * Long.BYTES;

    public Cursor {
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(id, "id must not be null");
    }

    public String encode() {
        ByteBuffer buffer = ByteBuffer.allocate(ENCODED_BYTES)
                .putLong(ChronoUnit.MICROS.between(Instant.EPOCH, createdAt))
                .putLong(id.getMostSignificantBits())
                .putLong(id.getLeastSignificantBits());
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer.array());
    }

    /** Fails with {@link InvalidCursorException} for anything that is not a cursor this class encoded. */
    public static Cursor decode(String value) {
        byte[] bytes;
        try {
            bytes = Base64.getUrlDecoder().decode(value);
        } catch (IllegalArgumentException ex) {
            throw new InvalidCursorException();
        }
        if (bytes.length != ENCODED_BYTES) {
            throw new InvalidCursorException();
        }
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        Instant createdAt = Instant.EPOCH.plus(buffer.getLong(), ChronoUnit.MICROS);
        return new Cursor(createdAt, new UUID(buffer.getLong(), buffer.getLong()));
    }
}
