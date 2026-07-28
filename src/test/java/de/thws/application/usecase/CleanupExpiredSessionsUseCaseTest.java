package de.thws.application.usecase;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.port.out.LogEntryPersistencePort;
import de.thws.application.port.out.SessionPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CleanupExpiredSessionsUseCaseTest {

    private ApplicationService service;

    private SessionPersistencePort sessionPort;
    private LogEntryPersistencePort logPort;

    @BeforeEach
    void setup() throws Exception {
        service = new ApplicationService();

        sessionPort = mock(SessionPersistencePort.class);
        logPort = mock(LogEntryPersistencePort.class);

        inject(service, "sessionPort", sessionPort);
        inject(service, "logPort", logPort);
    }

    @Test
    void deleteExpiredSessionsFails_returnsThatError() {
        NoContentResult delErr = new NoContentResult();
        delErr.setError(ErrorCode.PERSISTENCE_ERROR, "delete failed");

        when(sessionPort.deleteExpiredSessions(any(Instant.class)))
                .thenReturn(delErr);

        NoContentResult res = service.cleanupExpiredSessions();

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(sessionPort).deleteExpiredSessions(any(Instant.class));
        verifyNoInteractions(logPort);
    }

    @Test
    void deleteExpiredSessionsOk_andLogOk_returnsOk() {
        when(sessionPort.deleteExpiredSessions(any(Instant.class)))
                .thenReturn(new NoContentResult());
        when(logPort.append(any()))
                .thenReturn(new NoContentResult());

        NoContentResult res = service.cleanupExpiredSessions();

        assertFalse(res.hasError());

        verify(sessionPort).deleteExpiredSessions(any(Instant.class));
        verify(logPort).append(any());
    }

    @Test
    void deleteExpiredSessionsOk_butLogFails_returnsError() {
        when(sessionPort.deleteExpiredSessions(any(Instant.class)))
                .thenReturn(new NoContentResult());

        NoContentResult logErr = new NoContentResult();
        logErr.setError(ErrorCode.PERSISTENCE_ERROR, "log failed");

        when(logPort.append(any()))
                .thenReturn(logErr);

        NoContentResult res = service.cleanupExpiredSessions();

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(sessionPort).deleteExpiredSessions(any(Instant.class));
        verify(logPort).append(any());
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
