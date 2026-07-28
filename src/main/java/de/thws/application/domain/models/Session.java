package de.thws.application.domain.models;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public class Session {

    private final UserId userId;
    private final SessionToken token;
    private final Instant createdAt;
    private final Instant expiresAt;
    private final SessionId sessionId;

    public Session(UserId userId, SessionToken token, Instant createdAt, Instant expiresAt, SessionId sessionId) {
        this.userId = Objects.requireNonNull(userId);
        this.token = Objects.requireNonNull(token);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.expiresAt = Objects.requireNonNull(expiresAt);
        this.sessionId = Objects.requireNonNull(sessionId);

        if (!expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("expiresAt must be after createdAt");
        }
    }

    public static Session createNew(UserId userId, Duration ttl) {
        Instant now = Instant.now();
        return new Session(
                userId,
                SessionToken.random(),
                now,
                now.plus(Objects.requireNonNull(ttl)),
                SessionId.newId()
        );
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }

    public UserId getUserId() {
        return userId;
    }

    public SessionToken getToken() {
        return token;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public SessionId getId() {
        return sessionId;
    }
}
