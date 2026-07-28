package de.thws.application.usecase;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.models.*;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.domain.result.SingleResult;
import de.thws.application.port.out.LogEntryPersistencePort;
import de.thws.application.port.out.SessionPersistencePort;
import de.thws.application.port.out.UploadPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UploadFileUseCaseTest {

    private ApplicationService service;

    private SessionPersistencePort sessionPort;
    private UploadPersistencePort uploadPort;
    private LogEntryPersistencePort logPort;

    @BeforeEach
    void setup() throws Exception {
        service = new ApplicationService();

        sessionPort = mock(SessionPersistencePort.class);
        uploadPort = mock(UploadPersistencePort.class);
        logPort = mock(LogEntryPersistencePort.class);

        inject(service, "sessionPort", sessionPort);
        inject(service, "uploadPort", uploadPort);
        inject(service, "logPort", logPort);

        // WICHTIG: Config-Werte setzen
        inject(service, "uploadTtlDefaultSeconds", 3600L);
        inject(service, "uploadTtlMaxSeconds", 86400L);
    }

    @Test
    void tokenNull_returnsInvalidSessionToken() {
        InputStream content = new ByteArrayInputStream(new byte[]{1});

        SingleResult<Upload> res = service.uploadFile(
                null, "a.txt", content, 1, "test",
                Instant.now().plusSeconds(3600), 1
        );

        assertTrue(res.hasError());
        assertEquals(ErrorCode.INVALID_SESSION_TOKEN, res.getErrorCode());
        verifyNoInteractions(sessionPort, uploadPort, logPort);
    }

    @Test
    void sessionNotFound_returnsSessionNotFound() {
        SessionToken token = SessionToken.parse("t");
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>());

        InputStream content = new ByteArrayInputStream(new byte[]{1});

        SingleResult<Upload> res = service.uploadFile(
                token, "a.txt", content, 1, "test",
                Instant.now().plusSeconds(3600), 1
        );

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_NOT_FOUND, res.getErrorCode());
    }

    @Test
    void sessionExpired_returnsSessionExpired() {
        SessionToken token = SessionToken.parse("t");

        Session expired = new Session(
                UserId.newId(),
                token,
                Instant.now().minusSeconds(120),
                Instant.now().minusSeconds(60),
                SessionId.newId()
        );

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(expired));

        InputStream content = new ByteArrayInputStream(new byte[]{1});

        SingleResult<Upload> res = service.uploadFile(
                token, "a.txt", content, 1, "test",
                Instant.now().plusSeconds(3600), 1
        );

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_EXPIRED, res.getErrorCode());
    }

    @Test
    void filenameBlank_returnsBadRequest() {
        SessionToken token = SessionToken.parse("t");

        Session ok = new Session(
                UserId.newId(), token,
                Instant.now(), Instant.now().plusSeconds(3600),
                SessionId.newId()
        );

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        InputStream content = new ByteArrayInputStream(new byte[]{1});

        SingleResult<Upload> res = service.uploadFile(
                token, "   ", content, 1, "test",
                Instant.now().plusSeconds(3600), 1
        );

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());
    }

    @Test
    void success_returnsUpload_andPersistsContent_andLogs() {
        SessionToken token = SessionToken.parse("t");

        Session ok = new Session(
                UserId.newId(), token,
                Instant.now(), Instant.now().plusSeconds(3600),
                SessionId.newId()
        );

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));
        when(uploadPort.save(any())).thenAnswer(inv -> new SingleResult<>((Upload) inv.getArgument(0)));
        when(uploadPort.saveContent(any(), any(), anyLong())).thenReturn(new NoContentResult());
        when(logPort.append(any())).thenReturn(new NoContentResult());

        InputStream content = new ByteArrayInputStream(new byte[]{1, 2, 3});

        SingleResult<Upload> res = service.uploadFile(
                token, "a.txt", content, 3, "test",
                Instant.now().plusSeconds(3600), 1
        );

        assertFalse(res.hasError());
        assertNotNull(res.getResult());

        verify(uploadPort).save(any());
        verify(uploadPort).saveContent(any(), any(), eq(3L));
        verify(logPort).append(any());
    }

    private static void inject(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }
}
