package com.twitterclone.realtime;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RealtimeRepository {

    private final JdbcClient jdbc;

    RealtimeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Delivered to every listener on the channel when the current transaction commits, and never if it rolls back. */
    void notify(String channel, String payload) {
        jdbc.sql("SELECT pg_notify(:channel, :payload)")
                .param("channel", channel)
                .param("payload", payload)
                .query()
                .singleValue();
    }

    /** Which of the given users follow the author. */
    List<UUID> followersAmong(UUID authorId, List<UUID> users) {
        return jdbc.sql("""
                        SELECT follower_id FROM follows
                        WHERE followee_id = :authorId AND follower_id IN (:users)
                        """)
                .param("authorId", authorId)
                .param("users", users)
                .query(UUID.class)
                .list();
    }
}
