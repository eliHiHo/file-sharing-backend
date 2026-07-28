package de.thws.application.domain.security;

public interface PasswordHasher {
    String hash(String raw);
    boolean verify(String raw, String hash);
}
