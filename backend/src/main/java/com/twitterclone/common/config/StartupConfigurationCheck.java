package com.twitterclone.common.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * Checks the settings that come from environment variables before any bean is created. A missing or malformed value
 * stops startup with a message that names every wrong variable, instead of a failure deep inside the database setup
 * that names none. Registered in {@code META-INF/spring.factories}.
 */
public class StartupConfigurationCheck implements EnvironmentPostProcessor, Ordered {

    private static final String POSTGRESQL_URL_PREFIX = "jdbc:postgresql://";
    private static final int MAX_PORT = 65_535;

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        List<String> problems = problems(environment::getProperty);
        if (!problems.isEmpty()) {
            throw new InvalidConfigurationException(problems);
        }
    }

    // Runs right after the configuration files and .env are loaded, so a value set in any of them counts
    @Override
    public int getOrder() {
        return ConfigDataEnvironmentPostProcessor.ORDER + 1;
    }

    // Messages name the variable and never include its value, which may be a password or a URL with credentials
    static List<String> problems(UnaryOperator<String> settings) {
        List<String> problems = new ArrayList<>();

        String dbUrl = settings.apply("DB_URL");
        if (isBlank(dbUrl)) {
            problems.add("DB_URL is required");
        } else if (!dbUrl.startsWith(POSTGRESQL_URL_PREFIX)) {
            problems.add("DB_URL must start with " + POSTGRESQL_URL_PREFIX);
        }
        if (isBlank(settings.apply("DB_USER"))) {
            problems.add("DB_USER is required");
        }
        if (isBlank(settings.apply("DB_PASSWORD"))) {
            problems.add("DB_PASSWORD is required");
        }

        String port = settings.apply("SERVER_PORT");
        if (port != null && !isPort(port)) {
            problems.add("SERVER_PORT must be a number between 1 and " + MAX_PORT);
        }

        for (String flag : List.of("SESSION_COOKIE_SECURE", "APP_SEED_ENABLED")) {
            String value = settings.apply(flag);
            if (value != null && !value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                problems.add(flag + " must be true or false");
            }
        }

        // Not "framework": it believes the headers from any sender, while "native" only from trusted proxies
        String forwardHeaders = settings.apply("FORWARD_HEADERS_STRATEGY");
        if (forwardHeaders != null
                && !forwardHeaders.equalsIgnoreCase("none")
                && !forwardHeaders.equalsIgnoreCase("native")) {
            problems.add("FORWARD_HEADERS_STRATEGY must be none or native");
        }

        return problems;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isPort(String value) {
        try {
            int port = Integer.parseInt(value.strip());
            return port >= 1 && port <= MAX_PORT;
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}
