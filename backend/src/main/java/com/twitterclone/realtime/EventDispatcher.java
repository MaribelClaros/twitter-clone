package com.twitterclone.realtime;

import com.twitterclone.realtime.RealtimeEvent.NotificationCreated;
import com.twitterclone.realtime.RealtimeEvent.TweetPosted;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;

/** Sends each event to the connected users it concerns. */
@Service
class EventDispatcher implements DisposableBean {

    static final String NOTIFICATION = "notification";
    static final String TWEET = "tweet";

    // Keeps each query well under PostgreSQL's limit on bound parameters
    private static final int USERS_PER_QUERY = 1_000;

    private final EventStreams streams;
    private final RealtimeRepository repository;

    // Sending happens off the listening thread, so a slow client never delays the events of everyone else
    private final ExecutorService sender = Executors.newVirtualThreadPerTaskExecutor();

    EventDispatcher(EventStreams streams, RealtimeRepository repository) {
        this.streams = streams;
        this.repository = repository;
    }

    void dispatch(RealtimeEvent event) {
        sender.execute(() -> deliver(event));
    }

    void deliver(RealtimeEvent event) {
        switch (event) {
            case NotificationCreated created -> streams.sendTo(created.recipientId(), NOTIFICATION);
            case TweetPosted posted -> followersOnline(posted.authorId()).forEach(user -> streams.sendTo(user, TWEET));
        }
    }

    /**
     * The followers of the author who are connected to this instance. Asking only about those keeps the query small
     * even for an author with millions of followers. The author is left out, since their own client already shows
     * the tweet.
     */
    private List<UUID> followersOnline(UUID authorId) {
        List<UUID> connected = new ArrayList<>(streams.connectedUsers());
        connected.remove(authorId);
        List<UUID> followers = new ArrayList<>();
        for (int from = 0; from < connected.size(); from += USERS_PER_QUERY) {
            List<UUID> chunk = connected.subList(from, Math.min(from + USERS_PER_QUERY, connected.size()));
            followers.addAll(repository.followersAmong(authorId, chunk));
        }
        return followers;
    }

    @Override
    public void destroy() {
        sender.shutdownNow();
    }
}
