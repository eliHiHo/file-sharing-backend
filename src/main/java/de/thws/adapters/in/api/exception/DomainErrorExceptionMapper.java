package de.thws.adapters.in.api.exception;

import de.thws.adapters.in.api.dto.ErrorResponse;

import de.thws.application.domain.result.ErrorCode;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.Map;

@Provider
public class DomainErrorExceptionMapper
        implements ExceptionMapper<DomainErrorException> {

    private static final Map<ErrorCode, Integer> STATUS_MAP = Map.ofEntries(
            Map.entry(ErrorCode.UNAUTHORIZED, 401),
            Map.entry(ErrorCode.INVALID_SESSION_TOKEN, 401),

            Map.entry(ErrorCode.SESSION_NOT_FOUND, 404),
            Map.entry(ErrorCode.USER_NOT_FOUND, 404),
            Map.entry(ErrorCode.UPLOAD_NOT_FOUND, 404),

            Map.entry(ErrorCode.UPLOAD_EXPIRED, 410),
            Map.entry(ErrorCode.SESSION_EXPIRED, 401),
            Map.entry(ErrorCode.INTERNAL_ERROR, 500),

            Map.entry(ErrorCode.UPLOAD_ACCESS_DENIED, 403),

            Map.entry(ErrorCode.VIEW_LIMIT_REACHED, 410),

            Map.entry(ErrorCode.VALIDATION_FAILED, 422),
            Map.entry(ErrorCode.BAD_REQUEST, 400),

            Map.entry(ErrorCode.USERNAME_ALREADY_EXISTS, 409),

            Map.entry(ErrorCode.PERSISTENCE_ERROR, 500)
    );

    @Override
    public Response toResponse(DomainErrorException exception) {
        int status = STATUS_MAP.getOrDefault(
                exception.getErrorCode(),
                Response.Status.INTERNAL_SERVER_ERROR.getStatusCode()
        );

        return Response.status(status)
                .entity(new ErrorResponse(
                        exception.getErrorCode().name(),
                        exception.getMessage()
                ))
                .build();
    }
}
