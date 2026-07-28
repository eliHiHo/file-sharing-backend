package de.thws.application.domain.models;

import java.util.UUID;

public record UserId(UUID value) {

    public UserId {
        if (value == null) {
            throw new IllegalArgumentException("UserId must not be null");
        }
    }

    public static UserId newId() {
        return new UserId(UUID.randomUUID());
    }

}
