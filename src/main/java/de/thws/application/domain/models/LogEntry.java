package de.thws.application.domain.models;

import java.time.Instant;
import java.util.Objects;

public class LogEntry {

    private final UserId userId;
    private final SessionId sessionId;
    private final UploadId uploadId;
    private final Instant timestamp;
    private final String action;
    private final String reason;

    public LogEntry(
            UserId userId,
            SessionId sessionId,
            UploadId uploadId,
            Instant timestamp,
            String action,
            String reason
    ) {
        this.userId = userId;
        this.sessionId = sessionId;
        this.uploadId = uploadId;
        this.timestamp = Objects.requireNonNull(timestamp);
        this.action = requireNonBlank(action, "action");
        this.reason = reason;
    }

    public static LogEntry create(
            UserId userId,
            SessionId sessionId,
            UploadId uploadId,
            String action,
            String reason
    ) {
        return new LogEntry(
                userId,
                sessionId,
                uploadId,
                Instant.now(),
                action,
                reason
        );
    }

    public UserId getUserId() {
        return userId;
    }

    public SessionId getSessionId() {
        return sessionId;
    }

    public UploadId getUploadId() {
        return uploadId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getAction() {
        return action;
    }

    public String getReason() {
        return reason;
    }

    private static String requireNonBlank(String v, String name) {
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return v;
    }
}