package com.twitterclone.realtime;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Receives the events every instance publishes, with PostgreSQL LISTEN, and hands them to the dispatcher.
 *
 * <p>It holds its own connection, outside the pool, because LISTEN only works on a connection that stays open, and
 * keeping a pooled one would take it from the requests for good. If the connection drops it reconnects with a growing
 * pause. Events sent while it was down are lost, which is fine because they are only hints: clients load the real
 * state again whenever their stream reconnects.
 */
@Component
class PostgresEventListener implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(PostgresEventListener.class);

    private static final int WAIT_FOR_EVENTS_MILLIS = 10_000;
    private static final Duration FIRST_RETRY = Duration.ofSeconds(1);
    private static final Duration LONGEST_RETRY = Duration.ofSeconds(30);

    private final JdbcConnectionDetails database;
    private final EventDispatcher dispatcher;

    private volatile boolean running;

    PostgresEventListener(JdbcConnectionDetails database, EventDispatcher dispatcher) {
        this.database = database;
        this.dispatcher = dispatcher;
    }

    @Override
    public void start() {
        running = true;
        // A platform thread, since the driver blocks inside synchronized code, which would pin a virtual one
        Thread.ofPlatform().name("realtime-listener").daemon().start(this::listen);
    }

    // Does not wait for the thread. It notices within one wait and closes its own connection, since closing it from
    // here would block on the driver's lock until that wait ends. Being a daemon, it never holds up the shutdown
    @Override
    public void stop() {
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void listen() {
        Duration retry = FIRST_RETRY;
        while (running) {
            try (Connection listening = DriverManager.getConnection(
                    database.getJdbcUrl(), database.getUsername(), database.getPassword())) {
                try (Statement statement = listening.createStatement()) {
                    statement.execute("LISTEN " + RealtimePublisher.CHANNEL);
                }
                retry = FIRST_RETRY;
                PGConnection postgres = listening.unwrap(PGConnection.class);
                while (running) {
                    PGNotification[] notifications = postgres.getNotifications(WAIT_FOR_EVENTS_MILLIS);
                    if (notifications != null) {
                        for (PGNotification notification : notifications) {
                            RealtimeEvent.decode(notification.getParameter()).ifPresent(dispatcher::dispatch);
                        }
                    }
                }
            } catch (SQLException ex) {
                if (!running) {
                    return;
                }
                log.warn("Lost the connection for realtime events, retrying in {}", retry, ex);
                if (!pause(retry)) {
                    return;
                }
                retry = retry.multipliedBy(2).compareTo(LONGEST_RETRY) > 0 ? LONGEST_RETRY : retry.multipliedBy(2);
            }
        }
    }

    private static boolean pause(Duration duration) {
        try {
            Thread.sleep(duration);
            return true;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
