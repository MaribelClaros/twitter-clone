package com.twitterclone.like;

import static com.twitterclone.ClientIpTestSupport.fromClientIp;
import static com.twitterclone.ClientIpTestSupport.uniqueClientIp;
import static com.twitterclone.CsrfTestSupport.csrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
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
class LikeEndpointsTest {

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
    private String tweetId;

    @BeforeEach
    void createUsersAndTweet() throws Exception {
        userRepository.save(new User("ana@example.com", "ana", "Ana", passwordEncoder.encode(PASSWORD)));
        userRepository.save(new User("bob@example.com", "bob", "Bob", passwordEncoder.encode(PASSWORD)));
        ana = logIn("ana@example.com");
        bob = logIn("bob@example.com");
        MvcTestResult created = mvc.post()
                .uri("/api/tweets")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(ana)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": "hello"}
                        """)
                .exchange();
        tweetId = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
    }

    // Requests commit for real, so the tables are emptied to leave the shared database clean for other test classes
    @AfterEach
    void emptyTables() {
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void likeReturnsTheNewState() {
        assertLikeState(like(bob), 1, true);
    }

    @Test
    void likingTwiceCountsOnce() {
        like(bob);

        assertLikeState(like(bob), 1, true);
    }

    @Test
    void eachUserSeesWhetherTheyLikedIt() {
        like(bob);

        assertLikeState(like(ana), 2, true);
        assertLikeState(unlike(bob), 1, false);
    }

    @Test
    void unlikeReturnsTheNewState() {
        like(bob);

        assertLikeState(unlike(bob), 0, false);
    }

    @Test
    void unlikingWithoutLikingIsNotAnError() {
        assertLikeState(unlike(bob), 0, false);
    }

    @Test
    void listsShowTheLikeStateForTheViewer() {
        like(bob);

        MvcTestResult seenByBob = mvc.get()
                .uri("/api/users/ana/tweets")
                .with(fromClientIp(clientIp))
                .session(bob)
                .exchange();
        assertThat(seenByBob).bodyJson().extractingPath("$.items[0].likeCount").isEqualTo(1);
        assertThat(seenByBob).bodyJson().extractingPath("$.items[0].likedByMe").isEqualTo(true);

        MvcTestResult anasTimeline = mvc.get()
                .uri("/api/timeline")
                .with(fromClientIp(clientIp))
                .session(ana)
                .exchange();
        assertThat(anasTimeline)
                .bodyJson()
                .extractingPath("$.items[0].likeCount")
                .isEqualTo(1);
        assertThat(anasTimeline)
                .bodyJson()
                .extractingPath("$.items[0].likedByMe")
                .isEqualTo(false);
    }

    @Test
    void likingAnUnknownTweetReturnsNotFound() {
        tweetId = UUID.randomUUID().toString();

        MvcTestResult result = like(bob);

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Tweet not found.");
    }

    @Test
    void unlikingAnUnknownTweetReturnsNotFound() {
        tweetId = UUID.randomUUID().toString();

        assertThat(unlike(bob)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void likeRequiresASession() {
        MvcTestResult result = mvc.put()
                .uri("/api/tweets/{id}/like", tweetId)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void likeRequiresCsrfToken() {
        MvcTestResult result = mvc.put()
                .uri("/api/tweets/{id}/like", tweetId)
                .with(fromClientIp(clientIp))
                .session(bob)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
    }

    private static void assertLikeState(MvcTestResult result, int likeCount, boolean likedByMe) {
        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.likeCount").isEqualTo(likeCount);
        assertThat(result).bodyJson().extractingPath("$.likedByMe").isEqualTo(likedByMe);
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

    private MvcTestResult like(MockHttpSession session) {
        return mvc.put()
                .uri("/api/tweets/{id}/like", tweetId)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .exchange();
    }

    private MvcTestResult unlike(MockHttpSession session) {
        return mvc.delete()
                .uri("/api/tweets/{id}/like", tweetId)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .exchange();
    }
}
