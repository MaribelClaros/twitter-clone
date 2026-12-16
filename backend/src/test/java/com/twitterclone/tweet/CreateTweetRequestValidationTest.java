package com.twitterclone.tweet;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

class CreateTweetRequestValidationTest {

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
    void stripsSurroundingWhitespace() {
        assertThat(new CreateTweetRequest("  \n hello world \t").content()).isEqualTo("hello world");
    }

    @Test
    void acceptsTwoHundredEightyCharactersCountingCodePoints() {
        assertThat(violations(GRINNING_FACE.repeat(280))).isEmpty();
    }

    @Test
    void lengthIsCheckedAfterStripping() {
        assertThat(violations("  " + "a".repeat(280) + "  ")).isEmpty();
    }

    @Test
    void rejectsMoreThanTwoHundredEightyCharacters() {
        assertThat(violations(GRINNING_FACE.repeat(281)))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("must be at most 280 characters");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @MethodSource("blankContents")
    void rejectsBlankContent(String content) {
        // Checked by type, since outside Spring the default message follows the JVM locale
        assertThat(violations(content))
                .map(violation -> violation.getConstraintDescriptor().getAnnotation())
                .singleElement()
                .isInstanceOf(NotBlank.class);
    }

    // An em space (U+2003) is whitespace that String.trim() would not remove
    static Stream<String> blankContents() {
        return Stream.of("   ", "\n\t", Character.toString(0x2003));
    }

    private static Set<ConstraintViolation<CreateTweetRequest>> violations(String content) {
        return validator.validate(new CreateTweetRequest(content));
    }
}
