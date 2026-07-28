package de.thws.application.domain.result;

public enum ErrorCode {

    // Validation / input
    VALIDATION_FAILED,
    BAD_REQUEST,

    // Authentication / session
    UNAUTHORIZED,
    INVALID_SESSION_TOKEN,
    SESSION_EXPIRED,
    SESSION_NOT_FOUND,

    // Authorization
    UPLOAD_ACCESS_DENIED,

    // Resources
    USER_NOT_FOUND,
    UPLOAD_NOT_FOUND,
    USERNAME_ALREADY_EXISTS,
    UPLOAD_EXPIRED,
    VIEW_LIMIT_REACHED,

    // Server
    PERSISTENCE_ERROR,
    INTERNAL_ERROR
}
