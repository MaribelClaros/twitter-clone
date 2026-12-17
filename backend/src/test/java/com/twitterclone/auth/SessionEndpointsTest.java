package com.twitterclone.auth;

import static com.twitterclone.ClientIpTestSupport.fromClientIp;
import static com.twitterclone.ClientIpTestSupport.uniqueClientIp;
import static com.twitterclone.CsrfTestSupport.csrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import jakarta.servlet.http.Cookie;
import java.util.Arrays;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SessionEndpointsTest {

    private static final String PASSWORD = "correct-horse";
    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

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
    void meRequiresAuthentication() {
        MvcTestResult result =
                mvc.get().uri("/api/auth/me").with(fromClientIp(clientIp)).exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Authentication is required.");
    }

    @Test
    void anonymousRequestsDoNotCreateSessions() {
        MvcTestResult result =
                mvc.get().uri("/api/auth/me").with(fromClientIp(clientIp)).exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void loginStartsSessionThatAuthenticatesLaterRequests() {
        MvcTestResult result = login("ana@example.com", PASSWORD, new MockHttpSession());

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.username").isEqualTo("ana");
        assertThat(result).bodyJson().doesNotHavePath("$.passwordHash");
        assertThat(mvc.get().uri("/api/auth/me").with(fromClientIp(clientIp)).session(sessionOf(result)))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.email")
                .isEqualTo("ana@example.com");
    }

    @Test
    void sessionOfADeletedUserIsNoLongerAuthenticated() {
        MockHttpSession session = sessionOf(login("ana@example.com", PASSWORD, new MockHttpSession()));
        jdbcTemplate.update("DELETE FROM users WHERE username = 'ana'");

        assertThat(mvc.get().uri("/api/auth/me").with(fromClientIp(clientIp)).session(session))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loginIgnoresEmailCase() {
        assertThat(login("ANA@Example.com", PASSWORD, new MockHttpSession())).hasStatusOk();
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        MvcTestResult wrongPassword = login("ana@example.com", "wrong-password", new MockHttpSession());
        MvcTestResult unknownEmail = login("nobody@example.com", PASSWORD, new MockHttpSession());

        assertThat(wrongPassword).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(wrongPassword).bodyJson().extractingPath("$.detail").isEqualTo("Invalid email or password.");
        assertThat(unknownEmail).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(unknownEmail.getResponse().getContentAsString())
                .isEqualTo(wrongPassword.getResponse().getContentAsString());
    }

    @Test
    void failedLoginDoesNotAuthenticateTheSession() {
        MockHttpSession session = new MockHttpSession();
        login("ana@example.com", "wrong-password", session);

        assertThat(mvc.get().uri("/api/auth/me").with(fromClientIp(clientIp)).session(session))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loginRejectsBlankFields() {
        MvcTestResult result = login("", "", new MockHttpSession());

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors[*].field")
                .asArray()
                .containsExactly("email", "password");
    }

    @Test
    void loginChangesTheSessionIdAgainstSessionFixation() {
        MockHttpSession session = new MockHttpSession();
        String idBeforeLogin = session.getId();

        // Like a browser, the request carries the session cookie. The id is only rotated for a session the client sent
        MvcTestResult result = mvc.post()
                .uri("/api/auth/login")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .with(request -> {
                    request.setRequestedSessionId(idBeforeLogin);
                    return request;
                })
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("ana@example.com", PASSWORD))
                .exchange();

        assertThat(result).hasStatusOk();
        assertThat(sessionOf(result).getId()).isNotEqualTo(idBeforeLogin);
    }

    @Test
    void sessionDoesNotKeepThePasswordHash() {
        MvcTestResult result = login("ana@example.com", PASSWORD, new MockHttpSession());

        SecurityContext context = (SecurityContext)
                sessionOf(result).getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        AuthenticatedUser principal =
                (AuthenticatedUser) context.getAuthentication().getPrincipal();
        assertThat(principal.getPassword()).isNull();
        assertThat(context.getAuthentication().getCredentials()).isNull();
    }

    @Test
    void logoutEndsTheSession() {
        MockHttpSession session = sessionOf(login("ana@example.com", PASSWORD, new MockHttpSession()));

        MvcTestResult logout = mvc.post()
                .uri("/api/auth/logout")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .exchange();

        assertThat(logout).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/auth/me").with(fromClientIp(clientIp)).session(session))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void logoutRequiresCsrfToken() {
        MockHttpSession session = sessionOf(login("ana@example.com", PASSWORD, new MockHttpSession()));

        assertThat(mvc.post()
                        .uri("/api/auth/logout")
                        .with(fromClientIp(clientIp))
                        .session(session))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/auth/me").with(fromClientIp(clientIp)).session(session))
                .hasStatusOk();
    }

    // The real browser flow, without the test helper that fakes a valid CSRF token
    @Test
    void spaFlowWithCsrfCookieAndHeader() {
        MvcTestResult csrf =
                mvc.get().uri("/api/auth/csrf").with(fromClientIp(clientIp)).exchange();
        assertThat(csrf).hasStatus(HttpStatus.NO_CONTENT);
        Cookie csrfCookie = latestCookie(csrf.getResponse(), CSRF_COOKIE);
        assertThat(csrfCookie.isHttpOnly()).isFalse();

        MockHttpSession session = new MockHttpSession();
        MvcTestResult login = mvc.post()
                .uri("/api/auth/login")
                .with(fromClientIp(clientIp))
                .session(session)
                .cookie(csrfCookie)
                .header(CSRF_HEADER, csrfCookie.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("ana@example.com", PASSWORD))
                .exchange();
        assertThat(login).hasStatusOk();

        // Login issues a new CSRF token, and the client uses it from then on
        Cookie rotatedCookie = latestCookie(login.getResponse(), CSRF_COOKIE);
        assertThat(rotatedCookie.getValue()).isNotEqualTo(csrfCookie.getValue());

        MvcTestResult logout = mvc.post()
                .uri("/api/auth/logout")
                .with(fromClientIp(clientIp))
                .session(sessionOf(login))
                .cookie(rotatedCookie)
                .header(CSRF_HEADER, rotatedCookie.getValue())
                .exchange();
        assertThat(logout).hasStatus(HttpStatus.NO_CONTENT);
    }

    private MvcTestResult login(String email, String password, MockHttpSession session) {
        return mvc.post()
                .uri("/api/auth/login")
                .with(fromClientIp(clientIp))
                .with(csrfToken())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson(email, password))
                .exchange();
    }

    private static String loginJson(String email, String password) {
        return """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
    }

    private static MockHttpSession sessionOf(MvcTestResult result) {
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return session;
    }

    /** A response can clear a cookie and set it again, so the last non-expired one is the current value. */
    private static Cookie latestCookie(MockHttpServletResponse response, String name) {
        return Arrays.stream(response.getCookies())
                .filter(cookie -> cookie.getName().equals(name) && cookie.getMaxAge() != 0)
                .reduce((first, second) -> second)
                .orElseThrow(() -> new AssertionError("No " + name + " cookie in the response"));
    }
}
