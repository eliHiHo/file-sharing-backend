package de.thws.adapters.in.api.rest;

import de.thws.adapters.in.api.exception.DomainErrorException;
import de.thws.application.domain.result.ErrorCode;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class AuthParser {
    private AuthParser() {}

    public static Credentials requireBasic(String authorization) {
        if (authorization == null || !authorization.startsWith("Basic ")) {
            throw new DomainErrorException(ErrorCode.UNAUTHORIZED, "Authorization must be 'Basic <base64(user:pass)>'");
        }

        String b64 = authorization.substring("Basic ".length()).trim();

        String decoded;
        try {
            decoded = new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, "Invalid Basic credentials encoding", e);
        }

        int idx = decoded.indexOf(':');
        if (idx <= 0 || idx == decoded.length() - 1) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, "Basic credentials must be 'user:pass'");
        }

        return new Credentials(decoded.substring(0, idx), decoded.substring(idx + 1));
    }

    public static String requireBearerToken(String authorization) {
        if (authorization == null) {
            throw new DomainErrorException(ErrorCode.UNAUTHORIZED,
                    "Authorization must be 'Bearer <token>'");
        }

        String auth = authorization.trim();

        // Must start with "Bearer" and then either end or whitespace
        if (!auth.startsWith("Bearer") || (auth.length() > 6 && !Character.isWhitespace(auth.charAt(6)))) {
            throw new DomainErrorException(ErrorCode.UNAUTHORIZED,
                    "Authorization must be 'Bearer <token>'");
        }

        String token = auth.length() == 6 ? "" : auth.substring(6).trim(); // after "Bearer"
        if (token.isEmpty()) {
            throw new DomainErrorException(ErrorCode.INVALID_SESSION_TOKEN,
                    "Bearer token must not be blank");
        }
        return token;
    }


    public record Credentials(String user, String pass) {}
}
