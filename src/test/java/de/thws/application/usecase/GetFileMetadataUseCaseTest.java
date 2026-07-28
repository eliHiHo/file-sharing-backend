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

class GetFileMetadataUseCaseTest {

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
    }

    @Test
    void uploadIdNull_returnsBadRequest() {
        SingleResult<Upload> res = service.getFileMetadata(SessionToken.parse("t"), null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort);
    }

    @Test
    void tokenNull_returnsInvalidSessionToken() {
        SingleResult<Upload> res = service.getFileMetadata(null, UploadId.newId());

        assertTrue(res.hasError());
        assertEquals(ErrorCode.INVALID_SESSION_TOKEN, res.getErrorCode());

        verifyNoInteractions(uploadPort);
    }

    @Test
    void sessionNotFound_returnsSessionNotFound() {
        SessionToken token = SessionToken.parse("t");
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>());

        SingleResult<Upload> res = service.getFileMetadata(token, UploadId.newId());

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

        SingleResult<Upload> res = service.getFileMetadata(token, UploadId.newId());

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_EXPIRED, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verifyNoInteractions(uploadPort);
    }

    @Test
    void uploadFindError_isForwarded() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(5), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        SingleResult<Upload> findErr = new SingleResult<>();
        findErr.setError(ErrorCode.PERSISTENCE_ERROR, "db down");
        when(uploadPort.findById(uploadId)).thenReturn(findErr);

        SingleResult<Upload> res = service.getFileMetadata(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());
    }

    @Test
    void uploadNotFound_returnsUploadNotFound() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(5), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>());

        SingleResult<Upload> res = service.getFileMetadata(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_NOT_FOUND, res.getErrorCode());
    }

    @Test
    void uploadExpired_returnsUploadExpired() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(5), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Upload expiredUpload = new Upload(
                owner,
                uploadId,
                ok.getId(),
                "purpose",
                Instant.now().minusSeconds(120),
                Instant.now().minusSeconds(1),
                10,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(expiredUpload));

        SingleResult<Upload> res = service.getFileMetadata(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_EXPIRED, res.getErrorCode());
    }

    @Test
    void uploadNotOwned_returnsAccessDenied() {
        SessionToken token = SessionToken.parse("t");
        UserId sessionUser = UserId.newId();
        Session ok = new Session(sessionUser, token, Instant.now().minusSeconds(5), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        UserId otherOwner = UserId.newId();
        Upload upload = new Upload(
                otherOwner,
                uploadId,
                ok.getId(),
                "purpose",
                Instant.now().minusSeconds(5),
                Instant.now().plusSeconds(3600),
                10,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        SingleResult<Upload> res = service.getFileMetadata(token, uploadId);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UPLOAD_ACCESS_DENIED, res.getErrorCode());
    }

    @Test
    void success_returnsUpload() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(5), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        UploadId uploadId = UploadId.newId();
        Upload upload = new Upload(
                owner,
                uploadId,
                ok.getId(),
                "purpose",
                Instant.now().minusSeconds(5),
                Instant.now().plusSeconds(3600),
                10,
                0,
                "a.txt"
        );
        when(uploadPort.findById(uploadId)).thenReturn(new SingleResult<>(upload));

        SingleResult<Upload> res = service.getFileMetadata(token, uploadId);

        assertFalse(res.hasError());
        assertFalse(res.isEmpty());
        assertNotNull(res.getResult());
        assertEquals(uploadId, res.getResult().getId());
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
