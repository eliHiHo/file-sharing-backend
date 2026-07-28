package de.thws.application.usecase;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.models.*;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.domain.result.SingleResult;
import de.thws.application.port.out.LogEntryPersistencePort;
import de.thws.application.port.out.SessionPersistencePort;
import de.thws.application.port.out.UploadPersistencePort;
import de.thws.application.port.out.ViewPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DownloadFileUseCaseTest {

    private ApplicationService service;

    private SessionPersistencePort sessionPort;
    private UploadPersistencePort uploadPort;
    private ViewPersistencePort viewPort;
    private LogEntryPersistencePort logPort;

    @BeforeEach
    void setup() throws Exception {
        service = new ApplicationService();

        sessionPort = mock(SessionPersistencePort.class);
        uploadPort = mock(UploadPersistencePort.class);
        viewPort = mock(ViewPersistencePort.class);
        logPort = mock(LogEntryPersistencePort.class);

        inject(service, "sessionPort", sessionPort);
        inject(service, "uploadPort", uploadPort);
        inject(service, "viewPort", viewPort);
        inject(service, "logPort", logPort);
    }

    @Test
    void uploadIdNull_returnsBadRequest() {
        SessionToken token = SessionToken.parse("t");

        SingleResult<InputStream> res = service.downloadFile(token, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort, viewPort, logPort);
    }

    @Test
    void tokenNull_returnsInvalidSessionToken() {
        UploadId uploadId = UploadId.newId();

        SingleResult<InputStream> res = service.downloadFile(null, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.INVALID_SESSION_TOKEN, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort, viewPort, logPort);
    }

    @Test
    void sessionNotFound_returnsSessionNotFound() {
        SessionToken token = SessionToken.parse("t");
        UploadId uploadId = UploadId.newId();

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>()); // empty

        SingleResult<InputStream> res = service.downloadFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_NOT_FOUND, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verifyNoMoreInteractions(sessionPort);
        verifyNoInteractions(uploadPort, viewPort, logPort);
    }

    @Test
    void sessionExpired_returnsSessionExpired() {
        SessionToken token = SessionToken.parse("t");
        UploadId uploadId = UploadId.newId();

        Session expired = new Session(
                UserId.newId(),
                token,
                Instant.now().minusSeconds(120),
                Instant.now().minusSeconds(60),
                SessionId.newId()
        );
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(expired));

        SingleResult<InputStream> res = service.downloadFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_EXPIRED, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verifyNoInteractions(uploadPort, viewPort, logPort);
    }

    @Test
    void uploadNotFound_returnsUploadNotFound() {
        SessionToken token = SessionToken.parse("t");
        UploadId uploadId = UploadId.newId();

        Session s = validSession(token);
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(s));
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>()); // empty

        SingleResult<InputStream> res = service.downloadFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_NOT_FOUND, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verify(uploadPort).findById(uploadId);
        verifyNoInteractions(viewPort, logPort);
    }

    @Test
    void uploadAccessDenied_returnsUploadAccessDenied() {
        SessionToken token = SessionToken.parse("t");
        UploadId uploadId = UploadId.newId();

        UserId sessionUser = UserId.newId();
        Session s = validSession(token, sessionUser);

        Upload upload = new Upload(
                UserId.newId(),              // different owner!
                uploadId,
                s.getId(),
                "p",
                Instant.now().minusSeconds(10),
                Instant.now().plusSeconds(1000),
                0,
                0,
                "a.txt"
        );

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(s));
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        SingleResult<InputStream> res = service.downloadFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_ACCESS_DENIED, res.getErrorCode());

        verifyNoInteractions(viewPort, logPort);
        verify(uploadPort, never()).openContent(any());
        verify(uploadPort, never()).updateViewCount(any(), anyInt());
    }

    @Test
    void uploadExpired_returnsUploadExpired() {
        SessionToken token = SessionToken.parse("t");
        UploadId uploadId = UploadId.newId();

        UserId u = UserId.newId();
        Session s = validSession(token, u);

        Upload upload = new Upload(
                u,
                uploadId,
                s.getId(),
                "p",
                Instant.now().minusSeconds(200),
                Instant.now().minusSeconds(10),   // expired
                0,
                0,
                "a.txt"
        );

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(s));
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        SingleResult<InputStream> res = service.downloadFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_EXPIRED, res.getErrorCode());

        verify(uploadPort, never()).openContent(any());
        verifyNoInteractions(viewPort, logPort);
    }

    @Test
    void viewLimitReached_returnsViewLimitReached() {
        SessionToken token = SessionToken.parse("t");
        UploadId uploadId = UploadId.newId();

        UserId u = UserId.newId();
        Session s = validSession(token, u);

        Upload upload = new Upload(
                u,
                uploadId,
                s.getId(),
                "p",
                Instant.now().minusSeconds(10),
                Instant.now().plusSeconds(1000),
                1,
                1,              // already reached
                "a.txt"
        );

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(s));
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        SingleResult<InputStream> res = service.downloadFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.VIEW_LIMIT_REACHED, res.getErrorCode());

        verify(uploadPort, never()).openContent(any());
        verifyNoInteractions(viewPort, logPort);
    }

    @Test
    void openContentFails_returnsThatError() {
        SessionToken token = SessionToken.parse("t");
        UploadId uploadId = UploadId.newId();

        UserId u = UserId.newId();
        Session s = validSession(token, u);
        Upload upload = validUpload(u, uploadId, s.getId(), 0, 0);

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(s));
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        SingleResult<InputStream> openErr = new SingleResult<>();
        openErr.setError(ErrorCode.PERSISTENCE_ERROR, "io");
        when(uploadPort.openContent(uploadId)).thenReturn(openErr);

        SingleResult<InputStream> res = service.downloadFile(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(uploadPort).openContent(uploadId);
        verify(uploadPort, never()).updateViewCount(any(), anyInt());
        verifyNoInteractions(viewPort, logPort);
    }

    @Test
    void success_updatesViewCount_savesView_and_logs() {
        SessionToken token = SessionToken.parse("t");
        UploadId uploadId = UploadId.newId();

        UserId u = UserId.newId();
        Session s = validSession(token, u);

        // viewLimit 0 = unlimited
        Upload upload = validUpload(u, uploadId, s.getId(), 0, 0);

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(s));
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        InputStream content = new ByteArrayInputStream("x".getBytes());
        when(uploadPort.openContent(uploadId)).thenReturn(new SingleResult<>(content));

        when(uploadPort.updateViewCount(uploadId, 1)).thenReturn(new NoContentResult());
        when(viewPort.save(any(View.class))).thenReturn(new NoContentResult());
        when(logPort.append(any(LogEntry.class))).thenReturn(new NoContentResult());

        SingleResult<InputStream> res = service.downloadFile(token, uploadId);

        assertFalse(res.hasError());
        assertFalse(res.isEmpty());
        assertNotNull(res.getResult());

        verify(uploadPort).openContent(uploadId);
        verify(uploadPort).updateViewCount(uploadId, 1);
        verify(viewPort).save(any(View.class));
        verify(logPort).append(any(LogEntry.class));
        verify(uploadPort, never()).delete(any());
    }

    @Test
    void success_whenLimitReachedAfterDownload_autoDeletesUpload_bestEffort() {
        SessionToken token = SessionToken.parse("t");
        UploadId uploadId = UploadId.newId();

        UserId u = UserId.newId();
        Session s = validSession(token, u);

        // limit=1, count=0 -> after download count=1 => reached => auto delete
        Upload upload = validUpload(u, uploadId, s.getId(), 1, 0);

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(s));
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        InputStream content = new ByteArrayInputStream("x".getBytes());
        when(uploadPort.openContent(uploadId)).thenReturn(new SingleResult<>(content));

        when(uploadPort.updateViewCount(uploadId, 1)).thenReturn(new NoContentResult());
        when(viewPort.save(any(View.class))).thenReturn(new NoContentResult());
        when(logPort.append(any(LogEntry.class))).thenReturn(new NoContentResult());
        when(uploadPort.delete(uploadId)).thenReturn(new NoContentResult());

        SingleResult<InputStream> res = service.downloadFile(token, uploadId);

        assertFalse(res.hasError());
        assertNotNull(res.getResult());

        verify(uploadPort).delete(uploadId);

        // optional: prüfen, dass AUTO_DELETE geloggt wurde
        ArgumentCaptor<LogEntry> cap = ArgumentCaptor.forClass(LogEntry.class);
        verify(logPort, atLeastOnce()).append(cap.capture());
        assertTrue(
                cap.getAllValues().stream().anyMatch(le -> "AUTO_DELETE".equals(le.getAction())),
                "Expected at least one AUTO_DELETE log entry"
        );
    }

    private static Session validSession(SessionToken token) {
        return validSession(token, UserId.newId());
    }

    private static Session validSession(SessionToken token, UserId userId) {
        Instant now = Instant.now();
        return new Session(
                userId,
                token,
                now.minusSeconds(10),
                now.plusSeconds(3600),
                SessionId.newId()
        );
    }

    private static Upload validUpload(UserId owner, UploadId uploadId, SessionId sessionId, int viewLimit, int viewCount) {
        Instant now = Instant.now();
        return new Upload(
                owner,
                uploadId,
                sessionId,
                "p",
                now.minusSeconds(10),
                now.plusSeconds(3600),
                viewLimit,
                viewCount,
                "a.txt"
        );
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
