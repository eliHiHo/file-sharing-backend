package de.thws.application.usecase;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.models.LogEntry;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.port.out.LogEntryPersistencePort;
import de.thws.application.port.out.UploadPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CleanupExpiredUploadsUseCaseTest {

    private ApplicationService service;

    private UploadPersistencePort uploadPort;
    private LogEntryPersistencePort logPort;

    @BeforeEach
    void setup() throws Exception {
        service = new ApplicationService();

        uploadPort = mock(UploadPersistencePort.class);
        logPort = mock(LogEntryPersistencePort.class);

        inject(service, "uploadPort", uploadPort);
        inject(service, "logPort", logPort);
    }

    @Test
    void deleteExpiredUploadsFails_returnsThatError_andDoesNotLog() {
        NoContentResult delErr = new NoContentResult();
        delErr.setError(ErrorCode.PERSISTENCE_ERROR, "deleteExpiredUploads failed");
        when(uploadPort.deleteExpiredUploads(any(Instant.class))).thenReturn(delErr);

        NoContentResult res = service.cleanupExpiredUploads();

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(uploadPort).deleteExpiredUploads(any(Instant.class));
        verifyNoInteractions(logPort);
    }

    @Test
    void deleteExpiredUploadsOk_butLogFails_returnsLogError() {
        when(uploadPort.deleteExpiredUploads(any(Instant.class))).thenReturn(new NoContentResult());

        NoContentResult logErr = new NoContentResult();
        logErr.setError(ErrorCode.PERSISTENCE_ERROR, "log failed");
        when(logPort.append(any(LogEntry.class))).thenReturn(logErr);

        NoContentResult res = service.cleanupExpiredUploads();

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(uploadPort).deleteExpiredUploads(any(Instant.class));
        verify(logPort).append(any(LogEntry.class));
    }

    @Test
    void success_deletesExpiredUploads_andLogs() {
        when(uploadPort.deleteExpiredUploads(any(Instant.class))).thenReturn(new NoContentResult());
        when(logPort.append(any(LogEntry.class))).thenReturn(new NoContentResult());

        NoContentResult res = service.cleanupExpiredUploads();

        assertFalse(res.hasError());

        verify(uploadPort).deleteExpiredUploads(any(Instant.class));
        verify(logPort).append(any(LogEntry.class));
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
