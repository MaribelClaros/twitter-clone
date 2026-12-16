package com.twitterclone.auth;

import com.twitterclone.common.ratelimit.RateLimiter;
import java.time.Duration;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Brute force protection for login and registration. Failed logins are counted per email and client IP together.
 */
@Component
class AuthRateLimits {

    private final RateLimiter loginAttemptsPerIp = new RateLimiter(20, Duration.ofMinutes(1));
    private final RateLimiter failedLoginsPerEmailAndIp = new RateLimiter(5, Duration.ofMinutes(15));
    private final RateLimiter registrationsPerIp = new RateLimiter(5, Duration.ofHours(1));

    void beforeLogin(String clientIp, String email) {
        loginAttemptsPerIp.consume(clientIp);
        failedLoginsPerEmailAndIp.check(emailAndIp(clientIp, email));
    }

    void loginFailed(String clientIp, String email) {
        failedLoginsPerEmailAndIp.record(emailAndIp(clientIp, email));
    }

    void loginSucceeded(String clientIp, String email) {
        failedLoginsPerEmailAndIp.reset(emailAndIp(clientIp, email));
    }

    void beforeRegistration(String clientIp) {
        registrationsPerIp.consume(clientIp);
    }

    private static String emailAndIp(String clientIp, String email) {
        return email.toLowerCase(Locale.ROOT) + "|" + clientIp;
    }
}
