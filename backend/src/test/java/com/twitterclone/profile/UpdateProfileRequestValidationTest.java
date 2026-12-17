package com.twitterclone.profile;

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
import org.junit.jupiter.params.provider.ValueSource;

class UpdateProfileRequestValidationTest {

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
    void fieldsLeftOutAreValid() {
        assertThat(invalidFields(new UpdateProfileRequest(null, null))).isEmpty();
    }

    @Test
    void stripsSurroundingWhitespace() {
        UpdateProfileRequest request = new UpdateProfileRequest("  Ana  ", "  hello  ");

        assertThat(request.displayName()).isEqualTo("Ana");
        assertThat(request.bio()).isEqualTo("hello");
    }

    @Test
    void acceptsTheMaximumLengthsCountingCodePoints() {
        assertThat(invalidFields(new UpdateProfileRequest(GRINNING_FACE.repeat(50), GRINNING_FACE.repeat(160))))
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejectsBlankDisplayName(String displayName) {
        assertThat(invalidFields(new UpdateProfileRequest(displayName, null))).containsExactly("displayName");
    }

    @Test
    void rejectsDisplayNameOverFiftyCharacters() {
        assertThat(invalidFields(new UpdateProfileRequest("a".repeat(51), null)))
                .containsExactly("displayName");
    }

    @Test
    void acceptsEmptyBioToClearIt() {
        assertThat(invalidFields(new UpdateProfileRequest(null, "  "))).isEmpty();
    }

    @Test
    void rejectsBioOverOneHundredSixtyCharacters() {
        assertThat(invalidFields(new UpdateProfileRequest(null, "a".repeat(161))))
                .containsExactly("bio");
    }

    private static Set<String> invalidFields(UpdateProfileRequest request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }
}
