package com.twitterclone.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * Which address the rate limits count, through a real server. The forwarded header is handled by Tomcat itself, so
 * MockMvc, which skips Tomcat, cannot show it. Failed logins are limited to 5 per email and address, so a sixth one
 * tells whether two requests counted as the same address.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ForwardedClientIpTest {

    private static final int FAILED_LOGINS_ALLOWED = 5;

    @Nested
    @TestPropertySource(properties = "FORWARD_HEADERS_STRATEGY=native")
    class BehindATrustedProxy {

        @LocalServerPort
        private int port;

        @Test
        void countsTheAddressTheProxyForwards() throws Exception {
            Client client = new Client(port);
            String email = uniqueEmail();
            failLoginsUpToTheLimit(client, email, "203.0.113.10");

            assertThat(client.failLogin(email, "203.0.113.10")).isEqualTo(429);
            assertThat(client.failLogin(email, "203.0.113.11")).isEqualTo(401);
        }
    }

    @Nested
    @TestPropertySource(properties = "FORWARD_HEADERS_STRATEGY=none")
    class WithoutAProxy {

        @LocalServerPort
        private int port;

        @Test
        void ignoresTheHeaderSoAClientCannotChooseItsAddress() throws Exception {
            Client client = new Client(port);
            String email = uniqueEmail();
            failLoginsUpToTheLimit(client, email, "203.0.113.20");

            assertThat(client.failLogin(email, "203.0.113.21")).isEqualTo(429);
        }
    }

    @Nested
    @TestPropertySource(
            properties = {
                "FORWARD_HEADERS_STRATEGY=native",
                // Trusts only an address the test never sends from, as if the request skipped the proxy
                "server.tomcat.remoteip.internal-proxies=10\\.255\\.255\\.254"
            })
    class FromAnAddressThatIsNotTheProxy {

        @LocalServerPort
        private int port;

        @Test
        void ignoresTheHeader() throws Exception {
            Client client = new Client(port);
            String email = uniqueEmail();
            failLoginsUpToTheLimit(client, email, "203.0.113.30");

            assertThat(client.failLogin(email, "203.0.113.31")).isEqualTo(429);
        }
    }

    private static void failLoginsUpToTheLimit(Client client, String email, String forwardedFor) throws Exception {
        for (int i = 0; i < FAILED_LOGINS_ALLOWED; i++) {
            assertThat(client.failLogin(email, forwardedFor)).isEqualTo(401);
        }
    }

    private static String uniqueEmail() {
        return "forwarded-" + UUID.randomUUID() + "@example.com";
    }

    /** A browser-like client: it keeps cookies and sends the CSRF token the way the frontend does. */
    private static final class Client {

        private final CookieManager cookies = new CookieManager();
        private final HttpClient http =
                HttpClient.newBuilder().cookieHandler(cookies).build();
        private final String baseUrl;

        Client(int port) {
            this.baseUrl = "http://localhost:" + port;
        }

        int failLogin(String email, String forwardedFor) throws IOException, InterruptedException {
            String body = "{\"email\":\"%s\",\"password\":\"wrong-password\"}".formatted(email);
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/login"))
                    .header("Content-Type", "application/json")
                    .header("X-XSRF-TOKEN", csrfToken())
                    .header("X-Forwarded-For", forwardedFor)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        }

        private String csrfToken() throws IOException, InterruptedException {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/csrf"))
                    .build();
            http.send(request, HttpResponse.BodyHandlers.discarding());
            return cookies.getCookieStore().getCookies().stream()
                    .filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
                    .findFirst()
                    .orElseThrow()
                    .getValue();
        }
    }
}
