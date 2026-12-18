package com.twitterclone.realtime;

import com.twitterclone.auth.AuthenticatedUser;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * A stream of Server-Sent Events for the signed-in user: {@code notification} when they get a new notification,
 * {@code tweet} when someone they follow posts. Events carry no data. The client loads it through the regular
 * endpoints, which check permissions.
 */
@RestController
class EventStreamController {

    private final EventStreams streams;

    EventStreamController(EventStreams streams) {
        this.streams = streams;
    }

    @GetMapping(path = "/api/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events(@AuthenticationPrincipal AuthenticatedUser user, HttpSession session) {
        return streams.open(user.id(), session.getId());
    }
}
