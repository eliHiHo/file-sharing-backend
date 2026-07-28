package de.thws.application.domain.models;

import java.time.Instant;
import java.util.Objects;

public class View {

    private final UserId userId;
    private final UploadId uploadId;
    private final Instant timestamp;

    public View(UserId userId, UploadId uploadId, Instant timestamp) {
        this.userId = Objects.requireNonNull(userId);
        this.uploadId = Objects.requireNonNull(uploadId);
        this.timestamp = Objects.requireNonNull(timestamp);
    }

    public static View create(UserId userId, UploadId uploadId) {
        return new View(userId, uploadId, Instant.now());
    }

    public UserId getUserId() {
        return userId;
    }

    public UploadId getUploadId() {
        return uploadId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

}
