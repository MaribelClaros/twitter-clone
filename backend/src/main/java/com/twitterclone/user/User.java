package com.twitterclone.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "users")
public class User {

    /** Must match the users_username_format constraint in the database. */
    public static final String USERNAME_PATTERN = "^[A-Za-z0-9_]{3,15}$";

    /** Must match the users_display_name_length constraint in the database. */
    public static final int DISPLAY_NAME_MAX_LENGTH = 50;

    /** Must match the users_bio_length constraint in the database. */
    public static final int BIO_MAX_LENGTH = 160;

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String username;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Column(nullable = false)
    private String bio = "";

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected User() {}

    public User(String email, String username, String displayName, String passwordHash) {
        this.email = Objects.requireNonNull(email, "email must not be null").toLowerCase(Locale.ROOT);
        this.username = Objects.requireNonNull(username, "username must not be null");
        this.displayName = Objects.requireNonNull(displayName, "displayName must not be null")
                .strip();
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash must not be null");
    }

    public void changeDisplayName(String displayName) {
        this.displayName = Objects.requireNonNull(displayName, "displayName must not be null")
                .strip();
    }

    public void changeBio(String bio) {
        this.bio = Objects.requireNonNull(bio, "bio must not be null").strip();
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getBio() {
        return bio;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
