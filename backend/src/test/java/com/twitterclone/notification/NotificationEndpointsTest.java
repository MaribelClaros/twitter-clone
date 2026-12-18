package com.twitterclone.notification;

import static com.twitterclone.ClientIpTestSupport.fromClientIp;
import static com.twitterclone.ClientIpTestSupport.uniqueClientIp;
import static com.twitterclone.CsrfTestSupport.csrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class NotificationEndpointsTest {

    private static final String PASSWORD = "correct-horse";

    private final String clientIp = uniqueClientIp();

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession ana;
    private MockHttpSession bob;
    private MockHttpSession carl;

    @BeforeEach
    void createUsers() {
        for (String name : List.of("ana", "bob", "carl")) {
            userRepository.save(new User(
                    name + "@example.com",
                    name,
                    Character.toUpperCase(name.charAt(0)) + name.substring(1),
                    passwordEncoder.encode(PASSWORD)));
        }
        ana = logIn("ana@example.com");
        bob = logIn("bob@example.com");
        carl = logIn("carl@example.com");
    }

    // Requests commit for real, so the tables are emptied to leave the shared database clean for other test classes
    @AfterEach
    void emptyTables() {
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void aFollowNotifiesTheFollowedUser() {
        follow(bob, "ana");

        MvcTestResult list = list(ana, "");
        assertThat(list).hasStatusOk();
        assertThat(list).bodyJson().extractingPath("$.items[0].type").isEqualTo("follow");
        assertThat(list).bodyJson().extractingPath("$.items[0].actor.username").isEqualTo("bob");
        assertThat(list)
                .bodyJson()
                .extractingPath("$.items[0].actor.displayName")
                .isEqualTo("Bob");
        assertThat(list).bodyJson().extractingPath("$.items[0].tweet").isNull();
        assertThat(list).bodyJson().extractingPath("$.items[0].read").isEqualTo(false);
        assertThat(unreadCount(ana)).isEqualTo(1);
        assertThat(unreadCount(bob)).isZero();
    }

    @Test
    void aLikeNotifiesTheAuthorWithTheTweet() {
        String tweetId = tweet(ana, "my first tweet");

        like(bob, tweetId);

        MvcTestResult list = list(ana, "");
        assertThat(list).bodyJson().extractingPath("$.items[0].type").isEqualTo("like");
        assertThat(list).bodyJson().extractingPath("$.items[0].tweet.id").isEqualTo(tweetId);
        assertThat(list).bodyJson().extractingPath("$.items[0].tweet.content").isEqualTo("my first tweet");
        assertThat(list).bodyJson().extractingPath("$.items[0].comment").isNull();
    }

    @Test
    void eachCommentNotifiesTheAuthorWithTheTweetAndTheComment() {
        String tweetId = tweet(ana, "my first tweet");

        comment(bob, tweetId, "first thought");
        comment(bob, tweetId, "second thought");

        MvcTestResult list = list(ana, "");
        assertThat(list).bodyJson().extractingPath("$.items[0].type").isEqualTo("comment");
        assertThat(list).bodyJson().extractingPath("$.items[0].actor.username").isEqualTo("bob");
        assertThat(list).bodyJson().extractingPath("$.items[0].tweet.id").isEqualTo(tweetId);
        assertThat(list).bodyJson().extractingPath("$.items[0].tweet.content").isEqualTo("my first tweet");
        assertThat(list).bodyJson().extractingPath("$.items[0].comment.content").isEqualTo("second thought");
        assertThat(list).bodyJson().extractingPath("$.items[1].comment.content").isEqualTo("first thought");
        assertThat(unreadCount(ana)).isEqualTo(2);
    }

    @Test
    void commentingYourOwnTweetDoesNotNotify() {
        comment(ana, tweet(ana, "hello"), "replying to myself");

        assertThat(unreadCount(ana)).isZero();
    }

    @Test
    void deletingACommentRemovesItsNotification() {
        String commentId = JsonPath.read(body(comment(bob, tweet(ana, "hello"), "soon gone")), "$.id");

        assertThat(mvc.delete()
                        .uri("/api/comments/" + commentId)
                        .with(csrfToken())
                        .session(bob)
                        .exchange())
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(unreadCount(ana)).isZero();
    }

    @Test
    void likingYourOwnTweetDoesNotNotify() {
        like(ana, tweet(ana, "hello"));

        assertThat(unreadCount(ana)).isZero();
    }

    @Test
    void repeatingAnActionNeverNotifiesTwice() {
        follow(bob, "ana");
        unfollow(bob, "ana");
        follow(bob, "ana");
        String tweetId = tweet(ana, "hello");
        like(bob, tweetId);
        unlike(bob, tweetId);
        like(bob, tweetId);

        assertThat(unreadCount(ana)).isEqualTo(2);
    }

    @Test
    void listsNewestFirstAndPagesByCursor() {
        follow(bob, "ana");
        follow(carl, "ana");

        MvcTestResult first = list(ana, "?size=1");
        assertThat(first).bodyJson().extractingPath("$.items[0].actor.username").isEqualTo("carl");
        String cursor = JsonPath.read(body(first), "$.nextCursor");

        MvcTestResult second = list(ana, "?size=1&cursor=" + cursor);
        assertThat(second)
                .bodyJson()
                .extractingPath("$.items[0].actor.username")
                .isEqualTo("bob");
        assertThat(second).bodyJson().extractingPath("$.nextCursor").isNull();
    }

    @Test
    void marksReadUpToTheGivenNotificationOnly() {
        follow(bob, "ana");
        String older = JsonPath.read(body(list(ana, "")), "$.items[0].id");
        follow(carl, "ana");

        assertThat(markRead(ana, older)).hasStatus(HttpStatus.NO_CONTENT);

        // Carl's arrived after the list Ana saw, so it stays unread
        assertThat(unreadCount(ana)).isEqualTo(1);
        MvcTestResult list = list(ana, "");
        assertThat(list).bodyJson().extractingPath("$.items[0].read").isEqualTo(false);
        assertThat(list).bodyJson().extractingPath("$.items[1].read").isEqualTo(true);
    }

    @Test
    void cannotMarkAnotherUsersNotifications() {
        follow(bob, "ana");
        String anasNotification = JsonPath.read(body(list(ana, "")), "$.items[0].id");

        assertThat(markRead(carl, anasNotification)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(unreadCount(ana)).isEqualTo(1);
    }

    @Test
    void deletingTheTweetRemovesItsLikeNotifications() {
        String tweetId = tweet(ana, "soon gone");
        like(bob, tweetId);

        assertThat(mvc.delete()
                        .uri("/api/tweets/" + tweetId)
                        .with(csrfToken())
                        .session(ana)
                        .exchange())
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(unreadCount(ana)).isZero();
    }

    @Test
    void markReadNeedsTheId() {
        MvcTestResult result = mvc.post()
                .uri("/api/notifications/read")
                .with(csrfToken())
                .session(ana)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("upToId");
    }

    @Test
    void needsASession() {
        assertThat(mvc.get().uri("/api/notifications").exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/notifications/unread-count").exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult list(MockHttpSession session, String query) {
        return mvc.get().uri("/api/notifications" + query).session(session).exchange();
    }

    private int unreadCount(MockHttpSession session) {
        MvcTestResult result = mvc.get()
                .uri("/api/notifications/unread-count")
                .session(session)
                .exchange();
        assertThat(result).hasStatusOk();
        return JsonPath.read(body(result), "$.count");
    }

    private MvcTestResult markRead(MockHttpSession session, String upToId) {
        return mvc.post()
                .uri("/api/notifications/read")
                .with(csrfToken())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"upToId": "%s"}
                        """.formatted(upToId))
                .exchange();
    }

    private void follow(MockHttpSession session, String username) {
        assertThat(mvc.put()
                        .uri("/api/users/" + username + "/follow")
                        .with(csrfToken())
                        .session(session)
                        .exchange())
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    private void unfollow(MockHttpSession session, String username) {
        assertThat(mvc.delete()
                        .uri("/api/users/" + username + "/follow")
                        .with(csrfToken())
                        .session(session)
                        .exchange())
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    private String tweet(MockHttpSession session, String content) {
        MvcTestResult created = mvc.post()
                .uri("/api/tweets")
                .with(csrfToken())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": "%s"}
                        """.formatted(content))
                .exchange();
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(body(created), "$.id");
    }

    private MvcTestResult comment(MockHttpSession session, String tweetId, String content) {
        MvcTestResult created = mvc.post()
                .uri("/api/tweets/" + tweetId + "/comments")
                .with(csrfToken())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": "%s"}
                        """.formatted(content))
                .exchange();
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return created;
    }

    private void like(MockHttpSession session, String tweetId) {
        assertThat(mvc.put()
                        .uri("/api/tweets/" + tweetId + "/like")
                        .with(csrfToken())
                        .session(session)
                        .exchange())
                .hasStatusOk();
    }

    private void unlike(MockHttpSession session, String tweetId) {
        assertThat(mvc.delete()
                        .uri("/api/tweets/" + tweetId + "/like")
                        .with(csrfToken())
                        .session(session)
                        .exchange())
                .hasStatusOk();
    }

    private static String body(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (java.io.UnsupportedEncodingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private MockHttpSession logIn(String email) {
        MvcTestResult result = mvc.post()
                .uri("/api/auth/login")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, PASSWORD))
                .exchange();
        assertThat(result).hasStatusOk();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
