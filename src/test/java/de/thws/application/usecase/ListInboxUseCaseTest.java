package de.thws.application.usecase;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.models.*;
import de.thws.application.domain.result.CollectionResult;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.SingleResult;
import de.thws.application.port.out.SessionPersistencePort;
import de.thws.application.port.out.UploadPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ListInboxUseCaseTest {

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
    void tokenNull_returnsInvalidSessionToken() {
        CollectionResult<Upload> res = service.listInbox(null, 0, 20, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.INVALID_SESSION_TOKEN, res.getErrorCode());

        verifyNoInteractions(sessionPort, uploadPort);
    }

    @Test
    void sessionPortError_isForwarded() {
        SessionToken token = SessionToken.parse("t");

        SingleResult<Session> portErr = new SingleResult<>();
        portErr.setError(ErrorCode.PERSISTENCE_ERROR, "db down");
        when(sessionPort.findByToken(token)).thenReturn(portErr);

        CollectionResult<Upload> res = service.listInbox(token, 0, 20, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verifyNoInteractions(uploadPort);
    }

    @Test
    void sessionNotFound_returnsSessionNotFound() {
        SessionToken token = SessionToken.parse("t");
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>()); // empty

        CollectionResult<Upload> res = service.listInbox(token, 0, 20, null);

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

        CollectionResult<Upload> res = service.listInbox(token, 0, 20, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_EXPIRED, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verifyNoInteractions(uploadPort);
    }

    @Test
    void uploadPortError_isForwarded() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(5), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        CollectionResult<Upload> inboxErr = new CollectionResult<>();
        inboxErr.setError(ErrorCode.PERSISTENCE_ERROR, "query failed");
        when(uploadPort.findInboxByOwner(owner, 0, 20, null)).thenReturn(inboxErr);

        CollectionResult<Upload> res = service.listInbox(token, 0, 20, null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(sessionPort).findByToken(token);
        verify(uploadPort).findInboxByOwner(owner, 0, 20, null);
    }

    @Test
    void success_returnsInboxResult() {
        SessionToken token = SessionToken.parse("t");
        UserId owner = UserId.newId();
        Session ok = new Session(owner, token, Instant.now().minusSeconds(5), Instant.now().plusSeconds(3600), SessionId.newId());
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(ok));

        Upload u1 = new Upload(
                owner,
                UploadId.newId(),
                ok.getId(),
                "p",
                Instant.now().minusSeconds(10),
                Instant.now().plusSeconds(3600),
                0,
                0,
                "a.txt"
        );

        CollectionResult<Upload> inboxOk = new CollectionResult<>(List.of(u1));
        when(uploadPort.findInboxByOwner(owner, 0, 20, "x")).thenReturn(inboxOk);

        CollectionResult<Upload> res = service.listInbox(token, 0, 20, "x");

        assertFalse(res.hasError());
        assertFalse(res.isEmpty());
        assertEquals(1, res.getItems().size());
        assertEquals("a.txt", res.getItems().get(0).getFilename());

        verify(sessionPort).findByToken(token);
        verify(uploadPort).findInboxByOwner(owner, 0, 20, "x");
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
