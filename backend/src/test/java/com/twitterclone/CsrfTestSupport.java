package com.twitterclone;

import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Sends a CSRF token the way the SPA does: the same value in the XSRF-TOKEN cookie and the X-XSRF-TOKEN header.
 * Unlike spring-security-test's {@code csrf()}, it goes through the real CSRF filter and does not swap the token
 * repository of the shared security filter chain, which would leak into other tests.
 */
public final class CsrfTestSupport {

    private static final String TOKEN = "test-csrf-token";

    private CsrfTestSupport() {}

    public static RequestPostProcessor csrfToken() {
        return request -> {
            request.setCookies(new Cookie("XSRF-TOKEN", TOKEN));
            request.addHeader("X-XSRF-TOKEN", TOKEN);
            return request;
        };
    }
}
