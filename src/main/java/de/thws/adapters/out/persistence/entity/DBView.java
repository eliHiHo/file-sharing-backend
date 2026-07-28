package de.thws.adapters.out.persistence.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
public class DBView {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private DBUser user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "upload_id", insertable = false, updatable = false)
    private DBUpload upload;

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false , updatable = false)
    private UUID userId;

    @Column(name = "upload_id", nullable = false, updatable = false)
    private UUID uploadId;

    @Column(name = "viewed_at", nullable = false, updatable = false)
    private Instant viewedAt;

    protected DBView() {
        // JPA
    }

    public DBView(UUID id,
                  UUID userId,
                  UUID uploadId,
                  Instant viewedAt) {
        this.id = id;
        this.userId = userId;
        this.uploadId = uploadId;
        this.viewedAt = viewedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getUploadId() {
        return uploadId;
    }

    public Instant getViewedAt() {
        return viewedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DBView other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return 31;
    }
}
