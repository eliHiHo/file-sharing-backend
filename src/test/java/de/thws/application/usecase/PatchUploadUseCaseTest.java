package de.thws.application.usecase;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.models.*;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.SingleResult;
import de.thws.application.port.out.SessionPersistencePort;
import de.thws.application.port.out.UploadPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PatchUploadUseCaseTest {

    private ApplicationService service;

    private SessionPersistencePort sessionPort;
    private UploadPersistencePort uploadPort;

    @BeforeEach
    void setup() throws Exception {
        service = new ApplicationService();

        sessionPort = mock(SessionPersistencePort.class);
        uploadPort = mock(UploadPersistencePort.class);

        inject(service, "sessionPort", sessionPort);
        inject(service, "uploadPort", uploadPort);

        // damit TTL-Clamp nicht zufällig alles auf 0/klein zieht
        injectLong(service, "uploadTtlMaxSeconds", 3600L);
    }

    @Test
    void uploadIdNull_returnsBadRequest() {
        SingleResult<Upload> res = service.patchFile(SessionToken.parse("t"), null, 10L, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort);
    }

    @Test
    void nothingToPatch_returnsBadRequest() {
        SingleResult<Upload> res = service.patchFile(SessionToken.parse("t"), UploadId.newId(), null, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort);
    }

    @Test
    void ttlSecondsNonPositive_returnsBadRequest() {
        SingleResult<Upload> res = service.patchFile(SessionToken.parse("t"), UploadId.newId(), 0L, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort);
    }

    @Test
    void viewLimitNonPositive_returnsBadRequest() {
        SingleResult<Upload> res = service.patchFile(SessionToken.parse("t"), UploadId.newId(), null, 0);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort);
    }

    @Test
    void sessionTokenNull_returnsInvalidSessionToken() {
        SingleResult<Upload> res = service.patchFile(null, UploadId.newId(), 10L, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.INVALID_SESSION_TOKEN, res.getErrorCode());

        verifyNoInteractions(uploadPort);
    }

    @Test
    void sessionNotFound_returnsSessionNotFound() {
        SessionToken token = SessionToken.parse("t");
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>());

        SingleResult<Upload> res = service.patchFile(token, UploadId.newId(), 10L, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_NOT_FOUND, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verifyNoInteractions(uploadPort);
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

        SingleResult<Upload> res = service.patchFile(token, UploadId.newId(), 10L, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_EXPIRED, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verifyNoInteractions(uploadPort);
    }

    @Test
    void uploadFindError_isForwarded() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        SingleResult<Upload> findErr = new SingleResult<>();
        findErr.setError(ErrorCode.PERSISTENCE_ERROR, "db down");
        when(uploadPort.findById(uploadId)).thenReturn(findErr);

        SingleResult<Upload> res = service.patchFile(token, uploadId, 10L, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());
    }

    @Test
    void uploadNotFound_returnsUploadNotFound() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>());

        SingleResult<Upload> res = service.patchFile(token, uploadId, 10L, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_NOT_FOUND, res.getErrorCode());
    }

    @Test
    void uploadExpired_returnsUploadExpired() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Instant createdAt = Instant.now().minusSeconds(120);
        Upload expiredUpload = new Upload(
                owner,
                uploadId,
                ok.getId(),
                "p",
                createdAt,
                Instant.now().minusSeconds(10), // expired (after createdAt)
                10,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(expiredUpload));

        SingleResult<Upload> res = service.patchFile(token, uploadId, 10L, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_EXPIRED, res.getErrorCode());
    }

    @Test
    void uploadNotOwned_returnsAccessDenied() {
        SessionToken token = SessionToken.parse("t");
        UserId sessionUser = UserId.newId();
        Session ok = new Session(sessionUser, token, Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        UserId otherOwner = UserId.newId();
        Instant createdAt = Instant.now().minusSeconds(10);
        Upload upload = new Upload(
                otherOwner,
                uploadId,
                ok.getId(),
                "p",
                createdAt,
                Instant.now().plusSeconds(3600),
                10,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        SingleResult<Upload> res = service.patchFile(token, uploadId, 10L, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_ACCESS_DENIED, res.getErrorCode());
    }

    @Test
    void viewLimitNotGreaterThanCurrentViewCount_returnsBadRequest() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Instant createdAt = Instant.now().minusSeconds(10);
        Upload upload = new Upload(
                owner,
                uploadId,
                ok.getId(),
                "p",
                createdAt,
                Instant.now().plusSeconds(3600),
                10,
                5,              // viewCount = 5
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        SingleResult<Upload> res = service.patchFile(token, uploadId, null, 5); // must be > current viewCount

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verify(uploadPort, never()).save(any());
    }

    @Test
    void saveError_isForwarded() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Instant createdAt = Instant.now().minusSeconds(10);
        Upload upload = new Upload(
                owner,
                uploadId,
                ok.getId(),
                "p",
                createdAt,
                Instant.now().plusSeconds(3600),
                10,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        SingleResult<Upload> saveErr = new SingleResult<>();
        saveErr.setError(ErrorCode.PERSISTENCE_ERROR, "save failed");
        when(uploadPort.save(any(Upload.class))).thenReturn(saveErr);

        SingleResult<Upload> res = service.patchFile(token, uploadId, 10L, 20);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());
    }

    @Test
    void saveEmpty_returnsPersistenceError() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Instant createdAt = Instant.now().minusSeconds(10);
        Upload upload = new Upload(
                owner,
                uploadId,
                ok.getId(),
                "p",
                createdAt,
                Instant.now().plusSeconds(3600),
                10,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));
        when(uploadPort.save(any(Upload.class))).thenReturn(new SingleResult<>()); // empty

        SingleResult<Upload> res = service.patchFile(token, uploadId, 10L, 20);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());
    }

    @Test
    void success_updatesFields_andReturnsSavedUpload() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Instant createdAt = Instant.now().minusSeconds(10);
        Upload upload = new Upload(
                owner,
                uploadId,
                ok.getId(),
                "p",
                createdAt,
                Instant.now().plusSeconds(3600),
                10,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        // save gibt ein Upload zurück (hier: das gemutated object reicht)
        when(uploadPort.save(any(Upload.class))).thenAnswer(inv -> new SingleResult<>((Upload) inv.getArgument(0)));

        Instant before = Instant.now();
        SingleResult<Upload> res = service.patchFile(token, uploadId, 1L, 20);
        Instant after = Instant.now();

        assertFalse(res.hasError());
        assertNotNull(res.getResult());
        assertEquals(20, res.getResult().getViewLimit());

        // expiresAt sollte "ungefähr" now+1 sein (Toleranz wegen Laufzeit)
        Instant exp = res.getResult().getExpiresAt();
        assertTrue(exp.isAfter(before));                 // muss in Zukunft sein
        assertTrue(exp.isBefore(after.plusSeconds(2)));  // nicht völlig daneben

        verify(uploadPort).save(any(Upload.class));
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static void injectLong(Object target, String fieldName, long value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.setLong(target, value);
    }
}
