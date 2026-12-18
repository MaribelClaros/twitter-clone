package com.twitterclone.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twitterclone.TestcontainersConfiguration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Checks the constraints of the comments table, and of comment notifications, directly in SQL, so the database rejects
 * invalid data even if application code has a bug.
 */
@JdbcTest
@Import(TestcontainersConfiguration.class)
class CommentsTableTest {

    private static final String GRINNING_FACE = "😀";

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    private UUID anaId;
    private UUID bobId;
    private UUID tweetId;

    @BeforeEach
    void createUsersAndTweet() {
        anaId = user("ana");
        bobId = user("bob");
        tweetId = jdbc.queryForObject(
                "INSERT INTO tweets (author_id, content) VALUES (:author, 'hello') RETURNING id",
                Map.of("author", anaId),
                UUID.class);
    }

    @Test
    void generatesUuidV7IdAndCreationTime() {
        UUID id = comment(bobId, "nice");

        assertThat(id.version()).isEqualTo(7);
        assertThat(jdbc.queryForObject(
                        "SELECT created_at FROM comments WHERE id = :id", Map.of("id", id), Object.class))
                .isNotNull();
    }

    @Test
    void acceptsTwoHundredEightyCharactersCountingCodePoints() {
        comment(bobId, GRINNING_FACE.repeat(280));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 281})
    void rejectsContentOutOfRange(int length) {
        assertRejectedBy("comments_content_length", () -> comment(bobId, "a".repeat(length)));
    }

    @Test
    void rejectsUnknownTweet() {
        assertRejectedBy(
                "comments_tweet_id_fkey",
                () -> jdbc.update(
                        "INSERT INTO comments (tweet_id, author_id, content) VALUES (:tweet, :author, 'hi')",
                        Map.of("tweet", UUID.randomUUID(), "author", bobId)));
    }

    @Test
    void deletingTheTweetDeletesItsCommentsAndTheirNotifications() {
        notifyAbout(comment(bobId, "nice"));

        jdbc.update("DELETE FROM tweets WHERE id = :id", Map.of("id", tweetId));

        assertThat(count("comments")).isZero();
        assertThat(count("notifications")).isZero();
    }

    @Test
    void deletingTheCommenterDeletesTheirComments() {
        comment(bobId, "nice");

        jdbc.update("DELETE FROM users WHERE id = :id", Map.of("id", bobId));

        assertThat(count("comments")).isZero();
    }

    @Test
    void deletingACommentDeletesItsNotification() {
        UUID commentId = comment(bobId, "nice");
        notifyAbout(commentId);

        jdbc.update("DELETE FROM comments WHERE id = :id", Map.of("id", commentId));

        assertThat(count("notifications")).isZero();
    }

    @Test
    void notifiesEveryCommentOfTheSamePerson() {
        notifyAbout(comment(bobId, "first"));
        notifyAbout(comment(bobId, "second"));

        assertThat(count("notifications")).isEqualTo(2);
    }

    @Test
    void aCommentNotificationNeedsTheComment() {
        assertRejectedBy(
                "notifications_comment_only_for_comments",
                () -> jdbc.update("""
                        INSERT INTO notifications (recipient_id, actor_id, type, tweet_id)
                        VALUES (:ana, :bob, 'comment', :tweet)
                        """, Map.of("ana", anaId, "bob", bobId, "tweet", tweetId)));
    }

    @Test
    void onlyACommentNotificationHasAComment() {
        UUID commentId = comment(bobId, "nice");

        assertRejectedBy(
                "notifications_comment_only_for_comments",
                () -> jdbc.update("""
                        INSERT INTO notifications (recipient_id, actor_id, type, tweet_id, comment_id)
                        VALUES (:ana, :bob, 'like', :tweet, :comment)
                        """, Map.of("ana", anaId, "bob", bobId, "tweet", tweetId, "comment", commentId)));
    }

    private UUID user(String name) {
        return jdbc.queryForObject("""
                INSERT INTO users (email, username, display_name, password_hash)
                VALUES (:email, :name, :name, 'hash')
                RETURNING id
                """, Map.of("email", name + "@example.com", "name", name), UUID.class);
    }

    private UUID comment(UUID author, String content) {
        return jdbc.queryForObject(
                "INSERT INTO comments (tweet_id, author_id, content) VALUES (:tweet, :author, :content) RETURNING id",
                Map.of("tweet", tweetId, "author", author, "content", content),
                UUID.class);
    }

    private void notifyAbout(UUID commentId) {
        jdbc.update("""
                INSERT INTO notifications (recipient_id, actor_id, type, tweet_id, comment_id)
                VALUES (:ana, :bob, 'comment', :tweet, :comment)
                """, Map.of("ana", anaId, "bob", bobId, "tweet", tweetId, "comment", commentId));
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Map.of(), Long.class);
    }

    private static void assertRejectedBy(String constraint, Runnable insert) {
        assertThatThrownBy(insert::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
