package com.twitterclone.tweet;

import com.twitterclone.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "tweets")
public class Tweet {

    /** Must match the tweets_content_length constraint in the database. */
    public static final int CONTENT_MAX_LENGTH = 280;

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private User author;

    @Column(nullable = false, updatable = false)
    private String content;

    // Set by the database, so it is the exact value stored (microsecond precision) and every instance shares one clock.
    // Timelines are ordered and paginated by it.
    @Generated
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected Tweet() {}

    public Tweet(User author, String content) {
        this.author = Objects.requireNonNull(author, "author must not be null");
        this.content = Objects.requireNonNull(content, "content must not be null");
    }

    public UUID getId() {
        return id;
    }

    public User getAuthor() {
        return author;
    }

    public String getContent() {
        return content;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
