package com.twitterclone.follow;

import static com.twitterclone.ClientIpTestSupport.fromClientIp;
import static com.twitterclone.ClientIpTestSupport.uniqueClientIp;
import static com.twitterclone.CsrfTestSupport.csrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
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
class FollowEndpointsTest {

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

    @BeforeEach
    void createUsersAndLogIn() {
        userRepository.save(new User("ana@example.com", "ana", "Ana", passwordEncoder.encode(PASSWORD)));
        userRepository.save(new User("bob@example.com", "bob", "Bob", passwordEncoder.encode(PASSWORD)));
        userRepository.save(new User("carl@example.com", "carl", "Carl", passwordEncoder.encode(PASSWORD)));
        ana = logIn("ana@example.com");
    }

    // Requests commit for real, so the table is emptied to leave the shared database clean for other test classes
    @AfterEach
    void emptyTables() {
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void followsAUser() {
        assertThat(follow(ana, "bob")).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(anaFollowsBob()).isTrue();
    }

    @Test
    void followingTwiceIsNotAnError() {
        assertThat(follow(ana, "bob")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(follow(ana, "bob")).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(anaFollowsBob()).isTrue();
    }

    @Test
    void findsTheUserIgnoringCase() {
        assertThat(follow(ana, "BOB")).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(anaFollowsBob()).isTrue();
    }

    @Test
    void cannotFollowYourself() {
        MvcTestResult result = follow(ana, "ana");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("You cannot follow yourself.");
    }

    @Test
    void followingAnUnknownUserReturnsNotFound() {
        MvcTestResult result = follow(ana, "ghost");

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("User not found.");
    }

    @Test
    void unfollowsAUser() {
        follow(ana, "bob");

        assertThat(unfollow(ana, "bob")).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(anaFollowsBob()).isFalse();
    }

    @Test
    void unfollowingWithoutFollowingIsNotAnError() {
        assertThat(unfollow(ana, "bob")).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void unfollowingAnUnknownUserReturnsNotFound() {
        assertThat(unfollow(ana, "ghost")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void followRequiresASession() {
        MvcTestResult result = mvc.put()
                .uri("/api/users/bob/follow")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(anaFollowsBob()).isFalse();
    }

    @Test
    void followRequiresCsrfToken() {
        MvcTestResult result = mvc.put()
                .uri("/api/users/bob/follow")
                .with(fromClientIp(clientIp))
                .session(ana)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(anaFollowsBob()).isFalse();
    }

    @Test
    void listsFollowersNewestFollowFirstPageByPage() throws Exception {
        insertFollow("bob", "ana", "2026-12-16T12:00:00Z");
        insertFollow("carl", "ana", "2026-12-16T12:00:01Z");
        insertFollow("ana", "bob", "2026-12-16T12:00:02Z");

        MvcTestResult first = list(ana, "/api/users/ana/followers?size=1");
        assertThat(first).hasStatusOk();
        assertThat(first)
                .bodyJson()
                .extractingPath("$.items[*].username")
                .asArray()
                .containsExactly("carl");

        String nextCursor = JsonPath.read(first.getResponse().getContentAsString(), "$.nextCursor");
        MvcTestResult second = list(ana, "/api/users/ana/followers?size=1&cursor=" + nextCursor);
        assertThat(second).hasStatusOk();
        assertThat(second)
                .bodyJson()
                .extractingPath("$.items[*].username")
                .asArray()
                .containsExactly("bob");
        assertThat(second).bodyJson().extractingPath("$.nextCursor").isNull();
    }

    @Test
    void listsFollowingNewestFollowFirst() {
        insertFollow("bob", "ana", "2026-12-16T12:00:00Z");
        insertFollow("bob", "carl", "2026-12-16T12:00:01Z");
        insertFollow("ana", "bob", "2026-12-16T12:00:02Z");

        assertThat(list(ana, "/api/users/BOB/following"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.items[*].username")
                .asArray()
                .containsExactly("carl", "ana");
    }

    @Test
    void listItemsHaveThePublicProfileAndWhetherIFollowThemButNoIdOrEmail() {
        insertFollow("bob", "carl", "2026-12-16T12:00:00Z");
        insertFollow("ana", "bob", "2026-12-16T12:00:01Z");

        MvcTestResult result = list(ana, "/api/users/carl/followers");

        assertThat(result).hasStatusOk();
        assertThat(result)
                .bodyJson()
                .extractingPath("$.items[0]")
                .isEqualTo(Map.of("username", "bob", "displayName", "Bob", "bio", "", "followedByMe", true));
    }

    @Test
    void listingFollowsOfAnUnknownUserReturnsNotFound() {
        MvcTestResult followers = list(ana, "/api/users/ghost/followers");
        MvcTestResult following = list(ana, "/api/users/ghost/following");

        assertThat(followers).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(followers).bodyJson().extractingPath("$.detail").isEqualTo("User not found.");
        assertThat(following).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void listingRejectsInvalidCursorAndPageSize() {
        MvcTestResult cursor = list(ana, "/api/users/ana/followers?cursor=not-a-cursor");
        MvcTestResult size = list(ana, "/api/users/ana/following?size=51");

        assertThat(cursor).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(cursor).bodyJson().extractingPath("$.errors[0].field").isEqualTo("cursor");
        assertThat(size).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(size).bodyJson().extractingPath("$.errors[0].field").isEqualTo("size");
    }

    @Test
    void listingRequiresASession() {
        MvcTestResult result = mvc.get()
                .uri("/api/users/ana/followers")
                .with(fromClientIp(clientIp))
                .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private boolean anaFollowsBob() {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM follows f
                    JOIN users follower ON follower.id = f.follower_id
                    JOIN users followee ON followee.id = f.followee_id
                    WHERE follower.username = 'ana' AND followee.username = 'bob')
                """, Boolean.class));
    }

    private void insertFollow(String follower, String followee, String at) {
        jdbcTemplate.update("""
                INSERT INTO follows (follower_id, followee_id, created_at)
                SELECT follower.id, followee.id, ?
                FROM users follower, users followee
                WHERE follower.username = ? AND followee.username = ?
                """, Timestamp.from(Instant.parse(at)), follower, followee);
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

    private MvcTestResult follow(MockHttpSession session, String username) {
        return mvc.put()
                .uri("/api/users/{username}/follow", username)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .exchange();
    }

    private MvcTestResult unfollow(MockHttpSession session, String username) {
        return mvc.delete()
                .uri("/api/users/{username}/follow", username)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .exchange();
    }
}
