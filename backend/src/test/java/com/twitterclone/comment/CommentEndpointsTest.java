package com.twitterclone.comment;

import static com.twitterclone.ClientIpTestSupport.fromClientIp;
import static com.twitterclone.ClientIpTestSupport.uniqueClientIp;
import static com.twitterclone.CsrfTestSupport.csrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.io.UnsupportedEncodingException;
import java.util.List;
import java.util.UUID;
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
class CommentEndpointsTest {

    private static final String PASSWORD = "correct-horse";
    private static final String GRINNING_FACE = "😀";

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
    private String tweetId;

    @BeforeEach
    void createUsersAndTweet() {
        for (String name : List.of("ana", "bob")) {
            userRepository.save(new User(
                    name + "@example.com",
                    name,
                    Character.toUpperCase(name.charAt(0)) + name.substring(1),
                    passwordEncoder.encode(PASSWORD)));
        }
        ana = logIn("ana@example.com");
        bob = logIn("bob@example.com");
        tweetId = tweet(ana, "What do you think?");
    }

    // Requests commit for real, so the tables are emptied to leave the shared database clean for other test classes
    @AfterEach
    void emptyTables() {
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void commentingReturnsTheCommentWithItsAuthor() {
        MvcTestResult result = comment(bob, tweetId, "  I like it  ");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).bodyJson().extractingPath("$.content").isEqualTo("I like it");
        assertThat(result).bodyJson().extractingPath("$.author.username").isEqualTo("bob");
        assertThat(result).bodyJson().extractingPath("$.author.displayName").isEqualTo("Bob");
        assertThat(result).bodyJson().extractingPath("$.createdAt").isNotNull();
        assertThat(UUID.fromString(JsonPath.read(body(result), "$.id")).version())
                .isEqualTo(7);
    }

    @Test
    void listsCommentsOldestFirstPageByPage() {
        comment(bob, tweetId, "first");
        comment(ana, tweetId, "second");
        comment(bob, tweetId, "third");

        MvcTestResult first = list(ana, tweetId, "?size=2");
        assertThat(first).hasStatusOk();
        assertThat(first).bodyJson().extractingPath("$.items[*].content").isEqualTo(List.of("first", "second"));
        String cursor = JsonPath.read(body(first), "$.nextCursor");

        MvcTestResult second = list(ana, tweetId, "?size=2&cursor=" + cursor);
        assertThat(second).bodyJson().extractingPath("$.items[*].content").isEqualTo(List.of("third"));
        assertThat(second).bodyJson().extractingPath("$.nextCursor").isNull();
    }

    @Test
    void aTweetWithoutCommentsHasAnEmptyList() {
        MvcTestResult result = list(ana, tweetId, "");

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.items").asArray().isEmpty();
    }

    @Test
    void anUnknownTweetCannotBeCommentedOrListed() {
        String unknown = UUID.randomUUID().toString();

        assertThat(comment(bob, unknown, "hello")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(list(bob, unknown, "")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void acceptsTwoHundredEightyEmojis() {
        assertThat(comment(bob, tweetId, GRINNING_FACE.repeat(280))).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void rejectsTooLongOrBlankContent() {
        MvcTestResult tooLong = comment(bob, tweetId, "a".repeat(281));
        assertThat(tooLong).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(tooLong).bodyJson().extractingPath("$.errors[0].field").isEqualTo("content");

        assertThat(comment(bob, tweetId, "   ")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void requiresTheContent() {
        MvcTestResult result = mvc.post()
                .uri("/api/tweets/" + tweetId + "/comments")
                .with(csrfToken())
                .session(bob)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("content");
    }

    @Test
    void rejectsAnInvalidCursor() {
        assertThat(list(ana, tweetId, "?cursor=not-a-cursor")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void deletesYourOwnComment() {
        String commentId = JsonPath.read(body(comment(bob, tweetId, "oops")), "$.id");

        assertThat(delete(bob, commentId)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(list(bob, tweetId, ""))
                .bodyJson()
                .extractingPath("$.items")
                .asArray()
                .isEmpty();
        assertThat(delete(bob, commentId)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void cannotDeleteSomeoneElsesCommentEvenOnYourTweet() {
        String commentId = JsonPath.read(body(comment(bob, tweetId, "mine")), "$.id");

        MvcTestResult result = delete(ana, commentId);

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("You can only delete your own comments.");
        assertThat(list(ana, tweetId, ""))
                .bodyJson()
                .extractingPath("$.items")
                .asArray()
                .hasSize(1);
    }

    @Test
    void aTweetShowsHowManyCommentsItHas() {
        comment(bob, tweetId, "one");
        comment(ana, tweetId, "two");

        MvcTestResult single =
                mvc.get().uri("/api/tweets/" + tweetId).session(bob).exchange();
        assertThat(single).hasStatusOk();
        assertThat(single).bodyJson().extractingPath("$.content").isEqualTo("What do you think?");
        assertThat(single).bodyJson().extractingPath("$.author.username").isEqualTo("ana");
        assertThat(single).bodyJson().extractingPath("$.commentCount").isEqualTo(2);
        assertThat(single).bodyJson().extractingPath("$.likeCount").isEqualTo(0);

        MvcTestResult timeline = mvc.get().uri("/api/timeline").session(ana).exchange();
        assertThat(timeline)
                .bodyJson()
                .extractingPath("$.items[0].commentCount")
                .isEqualTo(2);
    }

    @Test
    void anUnknownTweetIsNotFound() {
        assertThat(mvc.get()
                        .uri("/api/tweets/" + UUID.randomUUID())
                        .session(ana)
                        .exchange())
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void needsASession() {
        assertThat(mvc.get().uri("/api/tweets/" + tweetId).exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/tweets/" + tweetId + "/comments").exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult comment(MockHttpSession session, String tweet, String content) {
        return mvc.post()
                .uri("/api/tweets/" + tweet + "/comments")
                .with(csrfToken())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"%s\"}".formatted(content))
                .exchange();
    }

    private MvcTestResult list(MockHttpSession session, String tweet, String query) {
        return mvc.get()
                .uri("/api/tweets/" + tweet + "/comments" + query)
                .session(session)
                .exchange();
    }

    private MvcTestResult delete(MockHttpSession session, String commentId) {
        return mvc.delete()
                .uri("/api/comments/" + commentId)
                .with(csrfToken())
                .session(session)
                .exchange();
    }

    private String tweet(MockHttpSession session, String content) {
        MvcTestResult created = mvc.post()
                .uri("/api/tweets")
                .with(csrfToken())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"%s\"}".formatted(content))
                .exchange();
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.commentCount").isEqualTo(0);
        return JsonPath.read(body(created), "$.id");
    }

    private static String body(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (UnsupportedEncodingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private MockHttpSession logIn(String email) {
        MvcTestResult result = mvc.post()
                .uri("/api/auth/login")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, PASSWORD))
                .exchange();
        assertThat(result).hasStatusOk();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
