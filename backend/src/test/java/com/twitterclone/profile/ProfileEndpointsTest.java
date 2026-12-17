package com.twitterclone.profile;

import static com.twitterclone.ClientIpTestSupport.fromClientIp;
import static com.twitterclone.ClientIpTestSupport.uniqueClientIp;
import static com.twitterclone.CsrfTestSupport.csrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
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
class ProfileEndpointsTest {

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

    @BeforeEach
    void createUsersAndLogIn() {
        userRepository.save(new User("ana@example.com", "ana", "Ana", passwordEncoder.encode(PASSWORD)));
        userRepository.save(new User("bob@example.com", "bob", "Bob", passwordEncoder.encode(PASSWORD)));
        ana = logIn("ana@example.com");
        bob = logIn("bob@example.com");
    }

    // Requests commit for real, so the table is emptied to leave the shared database clean for other test classes
    @AfterEach
    void emptyTables() {
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void returnsTheProfileWithCountersAndWithoutTheEmail() {
        assertThat(mvc.put()
                        .uri("/api/users/ana/follow")
                        .with(fromClientIp(clientIp))
                        .with(csrfToken())
                        .session(bob)
                        .exchange())
                .hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult result = get(bob, "ANA");

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.username").isEqualTo("ana");
        assertThat(result).bodyJson().extractingPath("$.displayName").isEqualTo("Ana");
        assertThat(result).bodyJson().extractingPath("$.followersCount").isEqualTo(1);
        assertThat(result).bodyJson().extractingPath("$.followingCount").isEqualTo(0);
        assertThat(result).bodyJson().extractingPath("$.tweetsCount").isEqualTo(0);
        assertThat(result).bodyJson().extractingPath("$.followedByMe").isEqualTo(true);
        assertThat(result).bodyJson().hasPath("$.createdAt");
        assertThat(result).bodyJson().doesNotHavePath("$.email");
        assertThat(result).bodyJson().doesNotHavePath("$.id");
    }

    @Test
    void unknownUserReturnsNotFound() {
        MvcTestResult result = get(ana, "ghost");

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("User not found.");
    }

    @Test
    void profileRequiresASession() {
        assertThat(mvc.get().uri("/api/users/ana").with(fromClientIp(clientIp)).exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void editsOwnProfile() {
        MvcTestResult result = patch(ana, "ana", """
                {"displayName": "  Ana B  ", "bio": "Hello 😀"}
                """);

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.displayName").isEqualTo("Ana B");
        assertThat(result).bodyJson().extractingPath("$.bio").isEqualTo("Hello 😀");
        assertThat(get(ana, "ana")).bodyJson().extractingPath("$.displayName").isEqualTo("Ana B");
    }

    @Test
    void keepsTheFieldsLeftOut() {
        patch(ana, "ana", """
                {"bio": "first bio"}
                """);

        MvcTestResult result = patch(ana, "ana", """
                {"displayName": "Ana B"}
                """);

        assertThat(result).bodyJson().extractingPath("$.displayName").isEqualTo("Ana B");
        assertThat(result).bodyJson().extractingPath("$.bio").isEqualTo("first bio");
    }

    @Test
    void emptyBioClearsIt() {
        patch(ana, "ana", """
                {"bio": "first bio"}
                """);

        assertThat(patch(ana, "ana", """
                        {"bio": ""}
                        """)).bodyJson().extractingPath("$.bio").isEqualTo("");
    }

    @Test
    void rejectsInvalidFieldsWithProblemDetail() {
        MvcTestResult result = patch(ana, "ana", """
                {"displayName": "   ", "bio": "%s"}
                """.formatted("a".repeat(161)));

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors[*].field")
                .asArray()
                .containsExactly("bio", "displayName");
        assertThat(get(ana, "ana")).bodyJson().extractingPath("$.displayName").isEqualTo("Ana");
    }

    @Test
    void cannotEditSomeoneElsesProfile() {
        MvcTestResult result = patch(bob, "ana", """
                {"displayName": "Hacked"}
                """);

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("You can only edit your own profile.");
        assertThat(get(ana, "ana")).bodyJson().extractingPath("$.displayName").isEqualTo("Ana");
    }

    @Test
    void editingAnUnknownUserReturnsNotFound() {
        assertThat(patch(ana, "ghost", """
                        {"displayName": "Name"}
                        """)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void editRequiresCsrfToken() {
        MvcTestResult result = mvc.patch()
                .uri("/api/users/ana")
                .with(fromClientIp(clientIp))
                .session(ana)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"displayName": "Ana B"}
                        """)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(ana, "ana")).bodyJson().extractingPath("$.displayName").isEqualTo("Ana");
    }

    private MvcTestResult get(MockHttpSession session, String username) {
        return mvc.get()
                .uri("/api/users/{username}", username)
                .with(fromClientIp(clientIp))
                .session(session)
                .exchange();
    }

    private MvcTestResult patch(MockHttpSession session, String username, String body) {
        return mvc.patch()
                .uri("/api/users/{username}", username)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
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
