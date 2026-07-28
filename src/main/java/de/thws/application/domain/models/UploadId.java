package de.thws.application.domain.models;

import java.util.UUID;

public record UploadId(UUID value) {

    public UploadId {
        if (value == null) {
            throw new IllegalArgumentException("UploadId must not be null");
        }
    }

    public static UploadId newId() {
        return new UploadId(UUID.randomUUID());
    }
}
