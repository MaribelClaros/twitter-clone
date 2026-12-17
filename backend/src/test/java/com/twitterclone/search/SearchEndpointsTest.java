package com.twitterclone.search;

import static com.twitterclone.ClientIpTestSupport.fromClientIp;
import static com.twitterclone.ClientIpTestSupport.uniqueClientIp;
import static com.twitterclone.CsrfTestSupport.csrfToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import java.util.Map;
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
class SearchEndpointsTest {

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
        userRepository.save(new User("bob@example.com", "bob", "Bob Search", passwordEncoder.encode(PASSWORD)));
        userRepository.save(new User("search@example.com", "search", "Search", passwordEncoder.encode(PASSWORD)));
        ana = logIn("ana@example.com");
    }

    // Requests commit for real, so the table is emptied to leave the shared database clean for other test classes
    @AfterEach
    void emptyTables() {
        jdbcTemplate.execute("TRUNCATE users CASCADE");
    }

    @Test
    void findsUsersBestMatchFirstWithTheirPublicFieldsOnly() {
        MvcTestResult result = search(" SEARCH ");

        assertThat(result).hasStatusOk();
        assertThat(result)
                .bodyJson()
                .extractingPath("$.items[*].username")
                .asArray()
                .containsExactly("search", "bob");
        assertThat(result)
                .bodyJson()
                .extractingPath("$.items[1]")
                .isEqualTo(Map.of("username", "bob", "displayName", "Bob Search", "bio", "", "followedByMe", false));
    }

    @Test
    void aUserNamedSearchStillHasAProfile() {
        MvcTestResult result = mvc.get()
                .uri("/api/users/search")
                .with(fromClientIp(clientIp))
                .session(ana)
                .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.username").isEqualTo("search");
    }

    @Test
    void requiresTheSearchText() {
        MvcTestResult result = mvc.get()
                .uri("/api/search/users")
                .with(fromClientIp(clientIp))
                .session(ana)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("The request has invalid fields.");
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("q");
        assertThat(result).bodyJson().extractingPath("$.errors[0].message").isEqualTo("is required");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejectsBlankText(String q) {
        MvcTestResult result = search(q);

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("q");
    }

    @Test
    void acceptsFiftyCharactersCountingEmojisAsOne() {
        assertThat(search("😀".repeat(50))).hasStatusOk();
    }

    @Test
    void rejectsTextLongerThanFiftyCharacters() {
        MvcTestResult result = search("a".repeat(51));

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("q");
        assertThat(result).bodyJson().extractingPath("$.errors[0].message").isEqualTo("must be at most 50 characters");
    }

    @Test
    void searchRequiresASession() {
        MvcTestResult result = mvc.get()
                .uri("/api/search/users?q={q}", "ana")
                .with(fromClientIp(clientIp))
                .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult search(String q) {
        return mvc.get()
                .uri("/api/search/users?q={q}", q)
                .with(fromClientIp(clientIp))
                .session(ana)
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
