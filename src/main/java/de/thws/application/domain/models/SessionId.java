package de.thws.application.domain.models;

import java.util.UUID;

public record SessionId(UUID value) {

    public SessionId {
        if (value == null) {
            throw new IllegalArgumentException("SessionId must not be null");
        }
    }

    public static SessionId newId() {
        return new SessionId(UUID.randomUUID());
    }
}
