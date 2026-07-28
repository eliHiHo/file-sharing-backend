package de.thws.application.port.in;


import de.thws.application.domain.result.NoContentResult;

public interface CleanupExpiredSessionsUseCase {
    NoContentResult cleanupExpiredSessions();
}