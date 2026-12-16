package com.twitterclone.auth;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RegisterRequestValidationTest {

    private static final String GRINNING_FACE = "😀";

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void acceptsValidRequest() {
        assertThat(invalidFields(request("ana@example.com", "ana_1", "Ana", "password")))
                .isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"not-an-email", "ana@", "@example.com"})
    void rejectsInvalidEmail(String email) {
        assertThat(invalidFields(request(email, "ana", "Ana", "password"))).containsExactly("email");
    }

    @Test
    void rejectsEmailLongerThan254Characters() {
        String email = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(58) + ".com";

        assertThat(email).hasSize(255);
        assertThat(invalidFields(request(email, "ana", "Ana", "password"))).containsExactly("email");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"ab", "abcdefghijklmnop", "ana-b", "añoño"})
    void rejectsInvalidUsername(String username) {
        assertThat(invalidFields(request("ana@example.com", username, "Ana", "password")))
                .containsExactly("username");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankDisplayName(String displayName) {
        assertThat(invalidFields(request("ana@example.com", "ana", displayName, "password")))
                .containsExactly("displayName");
    }

    @Test
    void countsDisplayNameLengthInCodePoints() {
        assertThat(invalidFields(request("ana@example.com", "ana", GRINNING_FACE.repeat(50), "password")))
                .isEmpty();
        assertThat(invalidFields(request("ana@example.com", "ana", GRINNING_FACE.repeat(51), "password")))
                .containsExactly("displayName");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"1234567"})
    void rejectsPasswordShorterThanEightCharacters(String password) {
        assertThat(invalidFields(request("ana@example.com", "ana", "Ana", password)))
                .containsExactly("password");
    }

    @Test
    void acceptsPasswordOfExactly72Bytes() {
        assertThat(invalidFields(request("ana@example.com", "ana", "Ana", "a".repeat(72))))
                .isEmpty();
    }

    @Test
    void rejectsPasswordLongerThan72Bytes() {
        // 19 emojis are only 19 characters but 76 bytes in UTF-8
        assertThat(invalidFields(request("ana@example.com", "ana", "Ana", GRINNING_FACE.repeat(19))))
                .containsExactly("password");
    }

    @Test
    void doesNotExposePasswordInToString() {
        assertThat(request("ana@example.com", "ana", "Ana", "secret-password").toString())
                .doesNotContain("secret-password");
    }

    private static RegisterRequest request(String email, String username, String displayName, String password) {
        return new RegisterRequest(email, username, displayName, password);
    }

    private static Set<String> invalidFields(RegisterRequest request) {
        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }
}
