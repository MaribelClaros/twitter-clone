package com.twitterclone.tweet;

import static org.assertj.core.api.Assertions.assertThat;

import com.twitterclone.TestcontainersConfiguration;
import com.twitterclone.user.User;
import com.twitterclone.user.UserRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class TweetRepositoryTest {

    @Autowired
    private TweetRepository tweetRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Test
    void savesTweetWithGeneratedIdAndTheCreationTimeStoredInTheDatabase() {
        User author = userRepository.saveAndFlush(new User("ana@example.com", "ana", "Ana", "hash"));

        Tweet saved = tweetRepository.saveAndFlush(new Tweet(author, "hello"));

        assertThat(saved.getId().version()).isEqualTo(7);
        Instant stored = jdbc.queryForObject(
                "SELECT created_at FROM tweets WHERE id = :id", Map.of("id", saved.getId()), Instant.class);
        // Compared before reloading, so this fails if the value came from the Java clock instead of the database
        assertThat(saved.getCreatedAt()).isEqualTo(stored);

        entityManager.clear();
        Tweet found = tweetRepository.findById(saved.getId()).orElseThrow();
        assertThat(found.getContent()).isEqualTo("hello");
        assertThat(found.getAuthor().getId()).isEqualTo(author.getId());
        assertThat(found.getCreatedAt()).isEqualTo(stored);
    }
}
