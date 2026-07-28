package de.thws.adapters.out.persistence.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
public class DBUpload {


    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_user_id", insertable = false, updatable = false)
    private DBUser owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", insertable = false, updatable = false)
    private DBSession session;

    public DBUser getOwner() { return owner; }
    public DBSession getSession() { return session; }



    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "owner_user_id", nullable = false, updatable = false)
    private UUID ownerUserId;

    @Column(name = "session_id", nullable = false, updatable = false)
    private UUID sessionId;

    @Column(name = "filename", nullable = false, length = 255)
    private String filename;

    @Column(name = "purpose", length = 255)
    private String purpose;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "view_limit", nullable = false)
    private int viewLimit;

    @Column(name = "view_count", nullable = false)
    private int viewCount;

    @Lob
    @Column(name = "content")
    private byte[] content;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    protected DBUpload() {
        // JPA
    }

    public DBUpload(UUID id,
                    UUID ownerUserId,
                    UUID sessionId,
                    String filename,
                    String purpose,
                    Instant createdAt,
                    Instant expiresAt,
                    int viewLimit,
                    int viewCount) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.sessionId = sessionId;
        this.filename = filename;
        this.purpose = purpose;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.viewLimit = viewLimit;
        this.viewCount = viewCount;
        this.sizeBytes = 0L;
        this.content = null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public String getFilename() {
        return filename;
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

    public byte[] getContent() {
        return content;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public void setViewCount(int viewCount) {
        this.viewCount = viewCount;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public void setContent(byte[] content) {
        this.content = content;
    }

    public void setSizeBytes(long sizeBytes) {
        this.sizeBytes = sizeBytes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DBUpload other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return 31;
    }
}
