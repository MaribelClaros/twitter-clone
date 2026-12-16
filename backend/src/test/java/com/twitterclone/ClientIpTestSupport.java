package com.twitterclone;

import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Rate limits are kept per client IP in beans shared by every test, so each test sends its requests from its own IP
 * and never consumes another test's limits.
 */
public final class ClientIpTestSupport {

    private static final AtomicInteger NEXT = new AtomicInteger(1);

    private ClientIpTestSupport() {}

    public static String uniqueClientIp() {
        int n = NEXT.getAndIncrement();
        return "10.%d.%d.%d".formatted((n >> 16) & 0xFF, (n >> 8) & 0xFF, n & 0xFF);
    }

    public static RequestPostProcessor fromClientIp(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }
}
