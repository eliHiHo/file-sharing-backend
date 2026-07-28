package de.thws.application.domain.models;

import java.util.UUID;

public record SessionToken(String value) {

    public SessionToken {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("SessionToken must not be blank");
        }
    }

    public static SessionToken random() {
        return new SessionToken(UUID.randomUUID().toString());
    }

    public static SessionToken parse(String raw) {
        return new SessionToken(raw);
    }

    public String asString() {
        return value;
    }
}
