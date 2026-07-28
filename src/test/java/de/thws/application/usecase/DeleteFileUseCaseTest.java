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

import java.lang.reflect.Field;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeleteFileUseCaseTest {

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
    }

    @Test
    void tokenNull_returnsInvalidSessionToken() {
        NoContentResult res = service.deleteFile(null, UploadId.newId());

        assertTrue(res.hasError());
        assertEquals(ErrorCode.INVALID_SESSION_TOKEN, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort, logPort);
    }

    @Test
    void uploadIdNull_returnsBadRequest() {
        NoContentResult res = service.deleteFile(SessionToken.parse("t"), null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort, logPort);
    }

    @Test
    void sessionNotFound_returnsSessionNotFound() {
        SessionToken token = SessionToken.parse("t");
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>()); // empty

        NoContentResult res = service.deleteFile(token, UploadId.newId());

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_NOT_FOUND, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verifyNoInteractions(uploadPort, logPort);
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

        NoContentResult res = service.deleteFile(token, UploadId.newId());

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_EXPIRED, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verifyNoInteractions(uploadPort, logPort);
    }

    @Test
    void uploadFindError_isForwarded() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = session(owner, token);
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        SingleResult<Upload> findErr = new SingleResult<>();
        findErr.setError(ErrorCode.PERSISTENCE_ERROR, "db down");
        when(uploadPort.findById(uploadId)).thenReturn(findErr);

        NoContentResult res = service.deleteFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(uploadPort).findById(uploadId);
        verify(uploadPort, never()).delete(any());
        verifyNoInteractions(logPort);
    }

    @Test
    void uploadNotFound_returnsUploadNotFound() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = session(owner, token);
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>()); // empty

        NoContentResult res = service.deleteFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_NOT_FOUND, res.getErrorCode());

        verify(uploadPort).findById(uploadId);
        verify(uploadPort, never()).delete(any());
        verifyNoInteractions(logPort);
    }

    @Test
    void uploadExpired_returnsUploadExpired() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = session(owner, token);
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Upload expiredUpload = new Upload(
                owner,
                uploadId,
                ok.getId(),
                "p",
                Instant.now().minusSeconds(120),
                Instant.now().minusSeconds(10), // expired
                0,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(expiredUpload));

        NoContentResult res = service.deleteFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_EXPIRED, res.getErrorCode());

        verify(uploadPort, never()).delete(any());
        verifyNoInteractions(logPort);
    }

    @Test
    void uploadNotOwned_returnsAccessDenied() {
        SessionToken token = SessionToken.parse("t");
        UserId sessionUser = UserId.newId();
        Session ok = session(sessionUser, token);
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Upload foreign = new Upload(
                UserId.newId(), // other owner
                uploadId,
                ok.getId(),
                "p",
                Instant.now().minusSeconds(10),
                Instant.now().plusSeconds(3600),
                0,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(foreign));

        NoContentResult res = service.deleteFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_ACCESS_DENIED, res.getErrorCode());

        verify(uploadPort, never()).delete(any());
        verifyNoInteractions(logPort);
    }

    @Test
    void deleteFails_isForwarded() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = session(owner, token);
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Upload upload = validUpload(owner, uploadId, ok.getId());
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        NoContentResult delErr = new NoContentResult();
        delErr.setError(ErrorCode.PERSISTENCE_ERROR, "delete failed");
        when(uploadPort.delete(uploadId)).thenReturn(delErr);

        NoContentResult res = service.deleteFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(uploadPort).delete(uploadId);
        verifyNoInteractions(logPort);
    }

    @Test
    void deleteOk_butLogFails_returnsError() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = session(owner, token);
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Upload upload = validUpload(owner, uploadId, ok.getId());
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        when(uploadPort.delete(uploadId)).thenReturn(new NoContentResult());

        NoContentResult logErr = new NoContentResult();
        logErr.setError(ErrorCode.PERSISTENCE_ERROR, "log failed");
        when(logPort.append(any(LogEntry.class))).thenReturn(logErr);

        NoContentResult res = service.deleteFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(uploadPort).delete(uploadId);
        verify(logPort).append(any(LogEntry.class));
    }

    @Test
    void success_deletes_and_logs() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = session(owner, token);
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Upload upload = validUpload(owner, uploadId, ok.getId());
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        when(uploadPort.delete(uploadId)).thenReturn(new NoContentResult());
        when(logPort.append(any(LogEntry.class))).thenReturn(new NoContentResult());

        NoContentResult res = service.deleteFile(token, uploadId);

        assertFalse(res.hasError());

        verify(uploadPort).delete(uploadId);
        verify(logPort).append(any(LogEntry.class));
    }

    private static Session session(UserId userId, SessionToken token) {
        Instant now = Instant.now();
        return new Session(
                userId,
                token,
                now.minusSeconds(10),
                now.plusSeconds(3600),
                SessionId.newId()
        );
    }

    private static Upload validUpload(UserId owner, UploadId uploadId, SessionId sessionId) {
        Instant now = Instant.now();
        return new Upload(
                owner,
                uploadId,
                sessionId,
                "p",
                now.minusSeconds(10),
                now.plusSeconds(3600),
                0,
                0,
                "a.txt"
        );
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
