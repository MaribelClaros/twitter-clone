package com.twitterclone.realtime;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.web.session.HttpSessionDestroyedEvent;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class RealtimeConfig {

    /** Turns the servlet container's session events into Spring events, so the streams of an ended session close. */
    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    SessionEndListener sessionEndListener(EventStreams streams) {
        return new SessionEndListener(streams);
    }

    /** A logout or an expired session ends that session's streams at once, instead of when they time out. */
    record SessionEndListener(EventStreams streams) {

        @EventListener
        void onSessionEnd(HttpSessionDestroyedEvent event) {
            streams.closeSession(event.getId());
        }
    }
}
