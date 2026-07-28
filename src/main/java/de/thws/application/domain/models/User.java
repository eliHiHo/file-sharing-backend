package de.thws.application.domain.models;

import java.time.Instant;
import java.util.Objects;

public class User {

    private final UserId id;
    private final String username;
    private final String passwordHash;
    private final Instant createdAt;

    public User(UserId id, String username, String passwordHash, Instant createdAt) {
        this.id = Objects.requireNonNull(id);
        this.username = requireNonBlank(username, "username");
        this.passwordHash = requireNonBlank(passwordHash, "passwordHash");
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public static User createNew(String username, String passwordHash) {
        return new User(
                UserId.newId(),
                username,
                passwordHash,
                Instant.now()
        );
    }

    public UserId getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    private static String requireNonBlank(String v, String name) {
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return v;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
