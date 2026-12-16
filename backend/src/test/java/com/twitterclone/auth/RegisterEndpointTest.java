package com.twitterclone.auth;

import static com.twitterclone.ClientIpTestSupport.fromClientIp;
import static com.twitterclone.ClientIpTestSupport.uniqueClientIp;
import static com.twitterclone.CsrfTestSupport.csrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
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
class RegisterEndpointTest {

    private static final String REGISTER_URL = "/api/auth/register";

    private final String clientIp = uniqueClientIp();

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // Requests commit for real instead of rolling back, so the table is emptied after each test to leave the shared
    // database clean for every other test class
    @AfterEach
    void emptyUsersTable() {
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void registersUserAndReturnsAccountWithoutPassword() {
        MvcTestResult result = register("Ana@Example.com", "ana_1", "Ana", "correct-horse");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).bodyJson().extractingPath("$.email").isEqualTo("ana@example.com");
        assertThat(result).bodyJson().extractingPath("$.username").isEqualTo("ana_1");
        assertThat(result).bodyJson().extractingPath("$.displayName").isEqualTo("Ana");
        assertThat(result).bodyJson().extractingPath("$.bio").isEqualTo("");
        assertThat(result).bodyJson().hasPath("$.id");
        assertThat(result).bodyJson().doesNotHavePath("$.password");
        assertThat(result).bodyJson().doesNotHavePath("$.passwordHash");
    }

    @Test
    void logsTheNewUserIn() {
        MvcTestResult result = register("ana@example.com", "ana", "Ana", "correct-horse");

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        assertThat(mvc.get().uri("/api/auth/me").with(fromClientIp(clientIp)).session(session))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.username")
                .isEqualTo("ana");
    }

    @Test
    void rejectsRequestWithoutCsrfToken() {
        MvcTestResult result = mvc.post()
                .uri(REGISTER_URL)
                .with(fromClientIp(clientIp))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "ana@example.com", "username": "ana", "displayName": "Ana", "password": "correct-horse"}
                        """)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(userRepository.count()).isZero();
    }

    @Test
    void storesPasswordAsBcryptHash() {
        register("ana@example.com", "ana", "Ana", "correct-horse");

        User user = userRepository.findAll().getFirst();
        assertThat(user.getPasswordHash()).startsWith("$2a$").isNotEqualTo("correct-horse");
        assertThat(passwordEncoder.matches("correct-horse", user.getPasswordHash()))
                .isTrue();
    }

    @Test
    void rejectsInvalidFieldsWithProblemDetail() {
        MvcTestResult result = register("not-an-email", "ana", "Ana", "short");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(400);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors[*].field")
                .asArray()
                .containsExactly("email", "password");
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors[0].message")
                .isEqualTo("must be a well-formed email address");
        assertThat(userRepository.count()).isZero();
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() {
        register("ana@example.com", "ana", "Ana", "correct-horse");

        MvcTestResult result = register("ANA@example.com", "other", "Other", "correct-horse");

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("email is already registered");
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("email");
        assertThat(userRepository.count()).isOne();
    }

    @Test
    void rejectsDuplicateUsernameIgnoringCase() {
        register("ana@example.com", "ana", "Ana", "correct-horse");

        MvcTestResult result = register("other@example.com", "ANA", "Other", "correct-horse");

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("username");
        assertThat(userRepository.count()).isOne();
    }

    @Test
    void rejectsMalformedJsonWithProblemDetail() {
        MvcTestResult result = mvc.post()
                .uri(REGISTER_URL)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ not json")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    private MvcTestResult register(String email, String username, String displayName, String password) {
        return mvc.post()
                .uri(REGISTER_URL)
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "username": "%s", "displayName": "%s", "password": "%s"}
                        """.formatted(email, username, displayName, password))
                .exchange();
    }
}
