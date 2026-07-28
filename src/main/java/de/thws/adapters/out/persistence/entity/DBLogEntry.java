package de.thws.adapters.out.persistence.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
public class DBLogEntry {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private DBUser user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", insertable = false, updatable = false)
    private DBSession session;


    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = true, updatable = false)
    private UUID userId;

    @Column(name = "session_id", nullable = true, updatable = false)
    private UUID sessionId;

    @Column(name = "upload_id", nullable = true, updatable = false)
    private UUID uploadId;

    @Column(name = "timestamp", nullable = false, updatable = false)
    private Instant timestamp;

    @Column(name = "action", nullable = false, length = 64)
    private String action;

    @Column(name = "reason", length = 255)
    private String reason;

    protected DBLogEntry() {
        // JPA
    }

    public DBLogEntry(UUID id,
                      UUID userId,
                      UUID sessionId,
                      UUID uploadId,
                      Instant timestamp,
                      String action,
                      String reason) {
        this.id = id;
        this.userId = userId;
        this.sessionId = sessionId;
        this.uploadId = uploadId;
        this.timestamp = timestamp;
        this.action = action;
        this.reason = reason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getUploadId() {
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DBLogEntry other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return 31;
    }
}
