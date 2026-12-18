package com.twitterclone.realtime;

import org.springframework.stereotype.Service;

/**
 * Publishes events through PostgreSQL, so every instance of the backend receives them and forwards them to the users
 * connected to it.
 */
@Service
public class RealtimePublisher {

    static final String CHANNEL = "flock_events";

    private final RealtimeRepository repository;

    RealtimePublisher(RealtimeRepository repository) {
        this.repository = repository;
    }

    /**
     * Must run inside the transaction that made the change. PostgreSQL delivers the event only when it commits, so a
     * change that rolls back never announces itself.
     */
    public void publish(RealtimeEvent event) {
        repository.notify(CHANNEL, event.encode());
    }
}
