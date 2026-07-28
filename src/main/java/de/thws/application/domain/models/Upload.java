package de.thws.application.domain.models;

import java.time.Instant;
import java.util.Objects;

public class Upload {

    private final UserId ownerUserId;
    private final UploadId id;
    private final SessionId sessionId;      // Upload gehört zu einer Session
    private final String purpose;           // aus dem Paper
    private final Instant createdAt;

    private Instant expiresAt;
    private int viewLimit;                  // 0 = unlimited
    private int viewCount;

    private final String filename;          // Dateiname des Uploads

    public Upload(
            UserId ownerUserId,
            UploadId id,
            SessionId sessionId,
            String purpose,
            Instant createdAt,
            Instant expiresAt,
            int viewLimit,
            int viewCount,
            String filename
    ) {
        this.ownerUserId = Objects.requireNonNull(ownerUserId);
        this.id = Objects.requireNonNull(id);
        this.sessionId = Objects.requireNonNull(sessionId);
        this.purpose = purpose; // purpose can be null or blank
        this.createdAt = Objects.requireNonNull(createdAt);
        this.filename = requireNonBlank(filename, "filename");

        setExpiresAt(expiresAt);
        setViewLimit(viewLimit);

        if (viewCount < 0) {
            throw new IllegalArgumentException("viewCount must be >= 0");
        }
        this.viewCount = viewCount;
    }

    /* ---------- Factory ---------- */

    public static Upload createNew(
            UserId ownerUserId,
            SessionId sessionId,
            String purpose,
            Instant expiresAt,
            int viewLimit,
            String filename
    ) {
        Instant now = Instant.now();
        return new Upload(
                ownerUserId,
                UploadId.newId(),
                sessionId,
                purpose,
                now,
                expiresAt,
                viewLimit,
                0,
                filename
        );
    }

    /* ---------- Domain Logic ---------- */

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }

    public boolean isViewLimitReached() {
        return viewLimit > 0 && viewCount >= viewLimit;
    }

    public boolean canBeDownloaded(Instant now) {
        return !isExpired(now) && !isViewLimitReached();
    }

    public void registerView(Instant now) {
        if (!canBeDownloaded(now)) {
            throw new IllegalStateException("Upload can no longer be downloaded");
        }
        this.viewCount++;
    }

    /* ---------- Getter ---------- */

    public UserId getOwnerUserId() {
        return ownerUserId;
    }

    public UploadId getId() {
        return id;
    }

    public SessionId getSessionId() {
        return sessionId;
    }

    public String getPurpose() {
        return purpose;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getViewLimit() {
        return viewLimit;
    }

    public int getViewCount() {
        return viewCount;
    }

    public String getFilename() {
        return filename;
    }

    /* ---------- Setter (mit Invarianten) ---------- */

    public void setViewLimit(int viewLimit) {
        if (viewLimit < 0) {
            throw new IllegalArgumentException("viewLimit must be >= 0");
        }
        // Optional aber sinnvoll: nicht unter current viewCount setzen
        if (viewLimit > 0 && viewLimit < this.viewCount) {
            throw new IllegalArgumentException("viewLimit must be >= current viewCount (or 0=unlimited)");
        }
        this.viewLimit = viewLimit;
    }

    public void setExpiresAt(Instant expiresAt) {
        Instant v = Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        if (!v.isAfter(createdAt)) {
            throw new IllegalArgumentException("expiresAt must be after createdAt");
        }
        this.expiresAt = v;
    }

    /* ---------- Helper ---------- */

    private static String requireNonBlank(String v, String name) {
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return v;
    }
}
