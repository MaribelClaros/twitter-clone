package com.twitterclone.realtime;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The open event streams of the users connected to this instance. Streams live in memory, so each instance only
 * reaches its own users. That is enough because every instance receives every event through PostgreSQL.
 */
@Component
class EventStreams implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(EventStreams.class);

    /** Each tab opens a stream. More than this per user closes the oldest, so one user cannot hold unbounded memory. */
    static final int MAX_STREAMS_PER_USER = 5;

    // Browsers reconnect on their own when a stream ends, which also checks again that the session is still valid
    private static final Duration STREAM_TIMEOUT = Duration.ofMinutes(15);

    private final Map<UUID, Deque<Stream>> streamsByUser = new ConcurrentHashMap<>();

    private volatile boolean running;

    record Stream(SseEmitter emitter, String sessionId) {}

    SseEmitter open(UUID userId, String sessionId) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT.toMillis());
        Stream stream = new Stream(emitter, sessionId);
        List<Stream> evicted = new ArrayList<>();
        // Inside compute, so a stream closing at the same moment cannot drop the list this one is added to
        streamsByUser.compute(userId, (id, streams) -> {
            Deque<Stream> list = streams == null ? new ConcurrentLinkedDeque<>() : streams;
            list.addLast(stream);
            while (list.size() > MAX_STREAMS_PER_USER) {
                evicted.add(list.pollFirst());
            }
            return list;
        });
        emitter.onCompletion(() -> remove(userId, stream));
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> remove(userId, stream));
        evicted.forEach(oldest -> oldest.emitter().complete());
        // Sent at once, so proxies pass the response through and the client knows the stream is live
        send(userId, stream, SseEmitter.event().name("ready").data("", MediaType.TEXT_PLAIN));
        return emitter;
    }

    /** Users of this instance with an open stream. */
    Set<UUID> connectedUsers() {
        return Set.copyOf(streamsByUser.keySet());
    }

    void sendTo(UUID userId, String eventName) {
        for (Stream stream : streams(userId)) {
            send(userId, stream, SseEmitter.event().name(eventName).data("", MediaType.TEXT_PLAIN));
        }
    }

    /** Ends the streams of a session that was logged out or expired, so they stop receiving events at once. */
    void closeSession(String sessionId) {
        streamsByUser
                .values()
                .forEach(streams -> streams.stream()
                        .filter(stream -> stream.sessionId().equals(sessionId))
                        .forEach(stream -> stream.emitter().complete()));
    }

    @Override
    public void start() {
        running = true;
    }

    // A stream never finishes on its own, so the graceful shutdown of the server would wait its whole timeout for
    // them. Lifecycles stop in reverse phase order, and this one stops before the server, so streams end first and
    // browsers reconnect to another instance
    @Override
    public void stop() {
        running = false;
        streamsByUser
                .values()
                .forEach(streams ->
                        List.copyOf(streams).forEach(stream -> stream.emitter().complete()));
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    // A comment line every so often keeps idle connections open through proxies, and finds the ones that are gone
    @Scheduled(fixedRate = 20_000)
    void heartbeat() {
        streamsByUser.forEach((userId, streams) -> {
            for (Stream stream : List.copyOf(streams)) {
                send(userId, stream, SseEmitter.event().comment("heartbeat"));
            }
        });
    }

    private List<Stream> streams(UUID userId) {
        Deque<Stream> streams = streamsByUser.get(userId);
        return streams == null ? List.of() : new ArrayList<>(streams);
    }

    private void send(UUID userId, Stream stream, SseEmitter.SseEventBuilder event) {
        try {
            stream.emitter().send(event);
        } catch (IOException | IllegalStateException ex) {
            // The client went away. Expected all the time, so not worth more than debug
            log.debug("Dropping a closed event stream", ex);
            remove(userId, stream);
        }
    }

    private void remove(UUID userId, Stream stream) {
        streamsByUser.computeIfPresent(userId, (id, streams) -> {
            streams.remove(stream);
            return streams.isEmpty() ? null : streams;
        });
    }
}
