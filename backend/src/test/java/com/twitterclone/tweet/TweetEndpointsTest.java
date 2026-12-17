package com.twitterclone.tweet;

import static com.twitterclone.ClientIpTestSupport.fromClientIp;
import static com.twitterclone.ClientIpTestSupport.uniqueClientIp;
import static com.twitterclone.CsrfTestSupport.csrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
class TweetEndpointsTest {

    private static final String PASSWORD = "correct-horse";

    private final String clientIp = uniqueClientIp();

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TweetRepository tweetRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession ana;
    private MockHttpSession bob;

    @BeforeEach
    void createUsersAndLogIn() {
        userRepository.save(new User("ana@example.com", "ana", "Ana", passwordEncoder.encode(PASSWORD)));
        userRepository.save(new User("bob@example.com", "bob", "Bob", passwordEncoder.encode(PASSWORD)));
        ana = logIn("ana@example.com");
        bob = logIn("bob@example.com");
    }

    // Requests commit for real, so the tables are emptied to leave the shared database clean for other test classes
    @AfterEach
    void emptyTables() {
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void createsTweetAndReturnsItWithItsAuthor() {
        MvcTestResult result = create(ana, "  hello world 😀  ");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).bodyJson().extractingPath("$.content").isEqualTo("hello world 😀");
        assertThat(result).bodyJson().extractingPath("$.author.username").isEqualTo("ana");
        assertThat(result).bodyJson().extractingPath("$.author.displayName").isEqualTo("Ana");
        assertThat(result).bodyJson().doesNotHavePath("$.author.email");
        assertThat(result).bodyJson().extractingPath("$.likeCount").isEqualTo(0);
        assertThat(result).bodyJson().extractingPath("$.likedByMe").isEqualTo(false);

        Tweet stored = tweetRepository.findAll().getFirst();
        assertThat(result)
                .bodyJson()
                .extractingPath("$.id")
                .isEqualTo(stored.getId().toString());
        assertThat(result)
                .bodyJson()
                .extractingPath("$.createdAt")
                .asString()
                .satisfies(createdAt -> assertThat(Instant.parse(createdAt)).isEqualTo(stored.getCreatedAt()));
    }

    @Test
    void rejectsInvalidContentWithProblemDetail() {
        MvcTestResult result = create(ana, "a".repeat(281));

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("content");
        assertThat(result).bodyJson().extractingPath("$.errors[0].message").isEqualTo("must be at most 280 characters");
        assertThat(tweetRepository.count()).isZero();
    }

    @Test
    void createRequiresASession() {
        MvcTestResult result = mvc.post()
                .uri("/api/tweets")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": "hello"}
                        """)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(tweetRepository.count()).isZero();
    }

    @Test
    void createRequiresCsrfToken() {
        MvcTestResult result = mvc.post()
                .uri("/api/tweets")
                .with(fromClientIp(clientIp))
                .session(ana)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": "hello"}
                        """)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(tweetRepository.count()).isZero();
    }

    @Test
    void deletesOwnTweet() {
        UUID id = createdTweetId(ana);

        assertThat(delete(ana, id.toString())).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(tweetRepository.existsById(id)).isFalse();
    }

    @Test
    void doesNotDeleteSomeoneElsesTweet() {
        UUID id = createdTweetId(ana);

        MvcTestResult result = delete(bob, id.toString());

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("You can only delete your own tweets.");
        assertThat(tweetRepository.existsById(id)).isTrue();
    }

    @Test
    void deletingUnknownTweetReturnsNotFound() {
        MvcTestResult result = delete(ana, UUID.randomUUID().toString());

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Tweet not found.");
    }

    @Test
    void deletingWithMalformedIdReturnsBadRequest() {
        MvcTestResult result = delete(ana, "not-a-uuid");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("id");
    }

    @Test
    void deleteRequiresASession() {
        UUID id = createdTweetId(ana);

        MvcTestResult result = mvc.delete()
                .uri("/api/tweets/{id}", id)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(tweetRepository.existsById(id)).isTrue();
    }

    @Test
    void listsAUsersTweetsNewestFirstPageByPage() throws Exception {
        for (String content : List.of("one", "two", "three")) {
            assertThat(create(ana, content)).hasStatus(HttpStatus.CREATED);
        }
        assertThat(create(bob, "bob's")).hasStatus(HttpStatus.CREATED);

        MvcTestResult first = list(bob, "/api/users/ana/tweets?size=2");
        assertThat(first).hasStatusOk();
        assertThat(first)
                .bodyJson()
                .extractingPath("$.items[*].content")
                .asArray()
                .containsExactly("three", "two");
        assertThat(first)
                .bodyJson()
                .extractingPath("$.items[0].author.username")
                .isEqualTo("ana");

        String nextCursor = JsonPath.read(first.getResponse().getContentAsString(), "$.nextCursor");
        MvcTestResult second = list(bob, "/api/users/ana/tweets?size=2&cursor=" + nextCursor);
        assertThat(second).hasStatusOk();
        assertThat(second)
                .bodyJson()
                .extractingPath("$.items[*].content")
                .asArray()
                .containsExactly("one");
        assertThat(second).bodyJson().extractingPath("$.nextCursor").isNull();
    }

    @Test
    void findsTheUserIgnoringCase() {
        assertThat(create(ana, "hello")).hasStatus(HttpStatus.CREATED);

        assertThat(list(ana, "/api/users/ANA/tweets"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.items[*].content")
                .asArray()
                .containsExactly("hello");
    }

    @Test
    void userWithoutTweetsHasAnEmptyLastPage() {
        MvcTestResult result = list(ana, "/api/users/bob/tweets");

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.items").asArray().isEmpty();
        assertThat(result).bodyJson().extractingPath("$.nextCursor").isNull();
    }

    @Test
    void listingAnUnknownUserReturnsNotFound() {
        MvcTestResult result = list(ana, "/api/users/ghost/tweets");

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("User not found.");
    }

    @Test
    void rejectsInvalidCursor() {
        MvcTestResult result = list(ana, "/api/users/ana/tweets?cursor=not-a-cursor");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("cursor");
        assertThat(result).bodyJson().extractingPath("$.errors[0].message").isEqualTo("is invalid");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "51"})
    void rejectsPageSizeOutOfRange(String size) {
        MvcTestResult result = list(ana, "/api/users/ana/tweets?size=" + size);

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("The request has invalid fields.");
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("size");
    }

    @Test
    void rejectsPageSizeThatIsNotANumber() {
        MvcTestResult result = list(ana, "/api/users/ana/tweets?size=many");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("size");
        assertThat(result).bodyJson().extractingPath("$.errors[0].message").isEqualTo("is invalid");
    }

    @Test
    void listingRequiresASession() {
        MvcTestResult result = mvc.get()
                .uri("/api/users/ana/tweets")
                .with(fromClientIp(clientIp))
                .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void timelineShowsOwnAndFollowedTweetsPageByPage() throws Exception {
        userRepository.save(new User("carl@example.com", "carl", "Carl", passwordEncoder.encode(PASSWORD)));
        MockHttpSession carl = logIn("carl@example.com");
        assertThat(follow(ana, "bob")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(create(ana, "ana 1")).hasStatus(HttpStatus.CREATED);
        assertThat(create(bob, "bob 1")).hasStatus(HttpStatus.CREATED);
        assertThat(create(carl, "carl, not followed")).hasStatus(HttpStatus.CREATED);
        assertThat(create(ana, "ana 2")).hasStatus(HttpStatus.CREATED);

        MvcTestResult first = list(ana, "/api/timeline?size=2");
        assertThat(first).hasStatusOk();
        assertThat(first)
                .bodyJson()
                .extractingPath("$.items[*].content")
                .asArray()
                .containsExactly("ana 2", "bob 1");

        String nextCursor = JsonPath.read(first.getResponse().getContentAsString(), "$.nextCursor");
        MvcTestResult second = list(ana, "/api/timeline?size=2&cursor=" + nextCursor);
        assertThat(second).hasStatusOk();
        assertThat(second)
                .bodyJson()
                .extractingPath("$.items[*].content")
                .asArray()
                .containsExactly("ana 1");
        assertThat(second).bodyJson().extractingPath("$.nextCursor").isNull();
    }

    @Test
    void timelineRejectsPageSizeOutOfRange() {
        MvcTestResult result = list(ana, "/api/timeline?size=51");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("size");
    }

    @Test
    void timelineRequiresASession() {
        assertThat(mvc.get().uri("/api/timeline").with(fromClientIp(clientIp)).exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult follow(MockHttpSession session, String username) {
        return mvc.put()
                .uri("/api/users/{username}/follow", username)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .exchange();
    }

    private MvcTestResult list(MockHttpSession session, String uri) {
        return mvc.get().uri(uri).with(fromClientIp(clientIp)).session(session).exchange();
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

    private MvcTestResult create(MockHttpSession session, String content) {
        return mvc.post()
                .uri("/api/tweets")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"%s\"}".formatted(content))
                .exchange();
    }

    private UUID createdTweetId(MockHttpSession session) {
        assertThat(create(session, "hello")).hasStatus(HttpStatus.CREATED);
        return tweetRepository.findAll().getFirst().getId();
    }

    private MvcTestResult delete(MockHttpSession session, String id) {
        return mvc.delete()
                .uri("/api/tweets/{id}", id)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .exchange();
    }
}
