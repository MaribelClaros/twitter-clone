package com.twitterclone.auth;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RateLimitEndpointsTest {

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

    @BeforeEach
    void createUser() {
        userRepository.save(new User("ana@example.com", "ana", "Ana", passwordEncoder.encode(PASSWORD)));
    }

    // Requests commit for real, so the table is emptied to leave the shared database clean for other test classes
    @AfterEach
    void emptyUsersTable() {
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void blocksLoginAfterFiveFailuresEvenWithTheRightPassword() {
        failLoginTimes(5, clientIp);

        MvcTestResult result = login("ana@example.com", PASSWORD, clientIp);

        assertThat(result).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Too many attempts. Try again later.");
        assertThat(result).headers().containsHeader(HttpHeaders.RETRY_AFTER);
        assertThat(Long.parseLong(result.getResponse().getHeader(HttpHeaders.RETRY_AFTER)))
                .isPositive();
    }

    @Test
    void failuresFromAnotherIpDoNotLockTheAccountOut() {
        failLoginTimes(5, uniqueClientIp());

        assertThat(login("ana@example.com", PASSWORD, clientIp)).hasStatusOk();
    }

    @Test
    void successfulLoginClearsPreviousFailures() {
        failLoginTimes(4, clientIp);
        assertThat(login("ana@example.com", PASSWORD, clientIp)).hasStatusOk();

        failLoginTimes(4, clientIp);

        assertThat(login("ana@example.com", PASSWORD, clientIp)).hasStatusOk();
    }

    @Test
    void limitsLoginAttemptsPerIpAcrossEmails() {
        for (int i = 0; i < 20; i++) {
            assertThat(login("user" + i + "@example.com", PASSWORD, clientIp)).hasStatus(HttpStatus.UNAUTHORIZED);
        }

        assertThat(login("ana@example.com", PASSWORD, clientIp)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void limitsRegistrationsPerIp() {
        for (int i = 0; i < 5; i++) {
            assertThat(register("user" + i)).hasStatus(HttpStatus.CREATED);
        }

        MvcTestResult result = register("user5");

        assertThat(result).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(userRepository.findByEmail("user5@example.com")).isEmpty();
    }

    private void failLoginTimes(int times, String ip) {
        for (int i = 0; i < times; i++) {
            assertThat(login("ana@example.com", "wrong-password", ip)).hasStatus(HttpStatus.UNAUTHORIZED);
        }
    }

    private MvcTestResult login(String email, String password, String ip) {
        return mvc.post()
                .uri("/api/auth/login")
                .with(fromClientIp(ip))
                .with(csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password))
                .exchange();
    }

    private MvcTestResult register(String username) {
        return mvc.post()
                .uri("/api/auth/register")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s@example.com", "username": "%s", "displayName": "User", "password": "%s"}
                        """.formatted(username, username, PASSWORD))
                .exchange();
    }
}
