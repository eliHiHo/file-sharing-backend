package de.thws.application.domain.security;

import jakarta.enterprise.context.ApplicationScoped;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

@ApplicationScoped
public class Pbkdf2PasswordHasher implements PasswordHasher {

    private static final String ALGO = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int SALT_LEN_BYTES = 16;

    private final SecureRandom rnd = new SecureRandom();

    @Override
    public String hash(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("raw password must not be blank");
        }

        byte[] salt = new byte[SALT_LEN_BYTES];
        rnd.nextBytes(salt);

        byte[] dk = pbkdf2(raw.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS);

        // Format: pbkdf2$iterations$saltBase64$hashBase64
        return "pbkdf2$" + ITERATIONS + "$" +
                Base64.getEncoder().encodeToString(salt) + "$" +
                Base64.getEncoder().encodeToString(dk);
    }

    @Override
    public boolean verify(String raw, String stored) {
        if (raw == null || raw.isBlank() || stored == null || stored.isBlank()) {
            return false;
        }

        String[] parts = stored.split("\\$");
        if (parts.length != 4) {
            return false;
        }
        if (!"pbkdf2".equals(parts[0])) {
            return false;
        }

        int it = Integer.parseInt(parts[1]);
        byte[] salt = Base64.getDecoder().decode(parts[2]);
        byte[] expected = Base64.getDecoder().decode(parts[3]);

        byte[] actual = pbkdf2(raw.toCharArray(), salt, it, expected.length * 8);

        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyLenBits) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyLenBits);
            SecretKeyFactory skf = SecretKeyFactory.getInstance(ALGO);
            return skf.generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("password hashing failed", e);
        }
    }
}
