package de.thws.adapters.in.api.exception;

import de.thws.application.domain.result.ErrorCode;

public class DomainErrorException extends RuntimeException {

    private final ErrorCode errorCode;

    public DomainErrorException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public DomainErrorException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
