package com.twitterclone.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twitterclone.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void savesUserWithGeneratedIdAndDefaults() {
        User saved = userRepository.saveAndFlush(new User("Ana@Example.com", "ana", "Ana", "hash"));

        User found = userRepository.findById(saved.getId()).orElseThrow();
        assertThat(found.getId().version()).isEqualTo(7);
        assertThat(found.getEmail()).isEqualTo("ana@example.com");
        assertThat(found.getUsername()).isEqualTo("ana");
        assertThat(found.getDisplayName()).isEqualTo("Ana");
        assertThat(found.getBio()).isEmpty();
        assertThat(found.getPasswordHash()).isEqualTo("hash");
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void generatesIdsThatGrowOverTime() {
        User first = userRepository.saveAndFlush(new User("ana@example.com", "ana", "Ana", "hash"));
        User second = userRepository.saveAndFlush(new User("bob@example.com", "bob", "Bob", "hash"));

        assertThat(second.getId()).isGreaterThan(first.getId());
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() {
        userRepository.saveAndFlush(new User("ana@example.com", "ana", "Ana", "hash"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(new User("ANA@example.com", "other", "Other", "hash")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("users_email_key");
    }

    @Test
    void rejectsDuplicateUsernameIgnoringCase() {
        userRepository.saveAndFlush(new User("ana@example.com", "ana", "Ana", "hash"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(new User("other@example.com", "ANA", "Other", "hash")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("users_username_lower_key");
    }
}
