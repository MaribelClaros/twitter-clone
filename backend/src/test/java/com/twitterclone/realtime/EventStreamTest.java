package com.twitterclone.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;

/** The whole path on a real server: an action commits, PostgreSQL delivers the event, the stream sends it. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
// The client talks plain HTTP, and like a browser it never sends a Secure cookie without HTTPS, so the session would
// not reach the server
@TestPropertySource(properties = "SESSION_COOKIE_SECURE=false")
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class EventStreamTest {

    private static final String PASSWORD = "correct-horse";
    private static final String END = "(stream ended)";

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EventStreams eventStreams;

    private Client ana;
    private Client bob;
    private Client carl;
    private final List<Stream<String>> openStreams = new ArrayList<>();

    @BeforeEach
    void createUsers() throws Exception {
        ana = logIn("ana");
        bob = logIn("bob");
        carl = logIn("carl");
    }

    @AfterEach
    void cleanUp() {
        openStreams.forEach(Stream::close);
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void tellsAUserAboutTheirNewNotifications() throws Exception {
        BlockingQueue<String> events = ana.openEvents();

        bob.send("PUT", "/api/users/ana/follow", null);

        assertThat(nextEvent(events)).isEqualTo("notification");
    }

    @Test
    void tellsFollowersAboutNewTweetsOnly() throws Exception {
        ana.send("PUT", "/api/users/bob/follow", null);
        BlockingQueue<String> events = ana.openEvents();
        BlockingQueue<String> bobsOwn = bob.openEvents();

        carl.send("POST", "/api/tweets", "{\"content\":\"ana does not follow me\"}");
        bob.send("POST", "/api/tweets", "{\"content\":\"hello followers\"}");

        // Events arrive in commit order, so had Carl's tweet reached Ana it would come first
        assertThat(nextEvent(events)).isEqualTo("tweet");
        carl.send("PUT", "/api/users/bob/follow", null);
        // Bob's next event is the follow, so his own tweet never reached him
        assertThat(nextEvent(bobsOwn)).isEqualTo("notification");
    }

    @Test
    void logoutEndsTheSessionsStreams(CapturedOutput output) throws Exception {
        BlockingQueue<String> events = ana.openEvents();

        ana.send("POST", "/api/auth/logout", null);

        assertThat(nextEvent(events)).isEqualTo(END);
        // Ending the stream dispatches its request again, after the session is gone. That must not fail
        assertThat(output).doesNotContain("AuthorizationDeniedException");
    }

    @Test
    void keepsOnlyTheNewestStreamsOfAUser() throws Exception {
        BlockingQueue<String> oldest = ana.openEvents();
        for (int i = 1; i < EventStreams.MAX_STREAMS_PER_USER; i++) {
            ana.openEvents();
        }

        BlockingQueue<String> newest = ana.openEvents();

        assertThat(nextEvent(oldest)).isEqualTo(END);
        bob.send("PUT", "/api/users/ana/follow", null);
        assertThat(nextEvent(newest)).isEqualTo("notification");
    }

    @Test
    void shutdownEndsOpenStreamsSoItDoesNotWaitForThem() throws Exception {
        BlockingQueue<String> events = ana.openEvents();

        try {
            eventStreams.stop();

            assertThat(nextEvent(events)).isEqualTo(END);
        } finally {
            eventStreams.start();
        }
    }

    @Test
    void needsASession() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/events"))
                .header("Accept", "text/event-stream")
                .build();

        int status = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.discarding())
                .statusCode();

        assertThat(status).isEqualTo(401);
    }

    private static String nextEvent(BlockingQueue<String> events) throws InterruptedException {
        String event = events.poll(10, TimeUnit.SECONDS);
        assertThat(event).as("an event within 10 seconds").isNotNull();
        return event;
    }

    private Client logIn(String username) throws Exception {
        String email = username + "@example.com";
        userRepository.save(new User(email, username, username, passwordEncoder.encode(PASSWORD)));
        Client client = new Client();
        int status = client.send(
                "POST", "/api/auth/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD));
        assertThat(status).isEqualTo(200);
        return client;
    }

    /** A browser-like client: it keeps cookies and sends the CSRF token the way the frontend does. */
    private final class Client {

        private final CookieManager cookies = new CookieManager();
        private final HttpClient http =
                HttpClient.newBuilder().cookieHandler(cookies).build();

        int send(String method, String path, String json) throws IOException, InterruptedException {
            HttpRequest request = HttpRequest.newBuilder(uri(path))
                    .header("Content-Type", "application/json")
                    .header("X-XSRF-TOKEN", csrfToken())
                    .method(
                            method,
                            json == null
                                    ? HttpRequest.BodyPublishers.noBody()
                                    : HttpRequest.BodyPublishers.ofString(json))
                    .build();
            int status =
                    http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            assertThat(status).as(method + " " + path).isLessThan(300);
            return status;
        }

        /**
         * Opens a stream and returns the names of its events as they arrive, then {@link #END} when it closes. Waits
         * for the first event, so the stream is registered before the test acts.
         */
        BlockingQueue<String> openEvents() throws Exception {
            HttpRequest request = HttpRequest.newBuilder(uri("/api/events"))
                    .header("Accept", "text/event-stream")
                    .build();
            HttpResponse<Stream<String>> response = http.send(request, HttpResponse.BodyHandlers.ofLines());
            assertThat(response.statusCode()).isEqualTo(200);
            openStreams.add(response.body());
            BlockingQueue<String> events = new LinkedBlockingQueue<>();
            Thread.ofVirtual().start(() -> {
                try {
                    response.body()
                            .filter(line -> line.startsWith("event:"))
                            .forEach(line -> events.add(line.substring("event:".length())));
                } catch (RuntimeException ex) {
                    // Closed by the test, same as an end
                }
                events.add(END);
            });
            assertThat(nextEvent(events)).isEqualTo("ready");
            return events;
        }

        private URI uri(String path) {
            return URI.create("http://localhost:" + port + path);
        }

        private String csrfToken() throws IOException, InterruptedException {
            http.send(HttpRequest.newBuilder(uri("/api/auth/csrf")).build(), HttpResponse.BodyHandlers.discarding());
            return cookies.getCookieStore().getCookies().stream()
                    .filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
                    .findFirst()
                    .orElseThrow()
                    .getValue();
        }
    }
}
