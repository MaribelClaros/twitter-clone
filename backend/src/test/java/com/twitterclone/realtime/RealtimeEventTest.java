package com.twitterclone.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.realtime.RealtimeEvent.NotificationCreated;
import com.twitterclone.realtime.RealtimeEvent.TweetPosted;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RealtimeEventTest {

    @Test
    void decodesWhatItEncodes() {
        UUID id = UUID.randomUUID();

        assertThat(RealtimeEvent.decode(new NotificationCreated(id).encode())).contains(new NotificationCreated(id));
        assertThat(RealtimeEvent.decode(new TweetPosted(id).encode())).contains(new TweetPosted(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "tweet", "tweet:not-a-uuid", "unknown:0193d2a0-0000-7000-8000-000000000001"})
    void ignoresAnythingElse(String payload) {
        assertThat(RealtimeEvent.decode(payload)).isEmpty();
    }
}
