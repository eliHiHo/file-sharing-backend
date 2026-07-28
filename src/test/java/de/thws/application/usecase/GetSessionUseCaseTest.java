package de.thws.application.usecase;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.models.Session;
import de.thws.application.domain.models.SessionId;
import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.models.UserId;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.SingleResult;
import de.thws.application.port.out.SessionPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GetSessionUseCaseTest {

    private ApplicationService service;
    private SessionPersistencePort sessionPort;

    @BeforeEach
    void setup() throws Exception {
        service = new ApplicationService();
        sessionPort = mock(SessionPersistencePort.class);

        inject(service, "sessionPort", sessionPort);
    }

    @Test
    void tokenNull_returnsInvalidSessionToken() {
        SingleResult<Session> res = service.getSession(null);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.INVALID_SESSION_TOKEN, res.getErrorCode());

        verifyNoInteractions(sessionPort);
    }

    @Test
    void portError_isForwarded() {
        SessionToken token = SessionToken.parse("t");
        SingleResult<Session> portErr = new SingleResult<>();
        portErr.setError(ErrorCode.PERSISTENCE_ERROR, "db down");

        when(sessionPort.findByToken(token)).thenReturn(portErr);

        SingleResult<Session> res = service.getSession(token);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(sessionPort).findByToken(token);
    }

    @Test
    void sessionNotFound_returnsSessionNotFound() {
        SessionToken token = SessionToken.parse("t");
        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>()); // empty

        SingleResult<Session> res = service.getSession(token);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_NOT_FOUND, res.getErrorCode());

        verify(sessionPort).findByToken(token);
    }

    @Test
    void expiredSession_returnsSessionExpired() {
        SessionToken token = SessionToken.parse("t");

        Instant createdAt = Instant.now().minusSeconds(120);
        Instant expiresAt = Instant.now().minusSeconds(60); // already expired
        Session expired = new Session(UserId.newId(), token, createdAt, expiresAt, SessionId.newId());

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(expired));

        SingleResult<Session> res = service.getSession(token);

        assertTrue(res.hasError());
        assertEquals(ErrorCode.SESSION_EXPIRED, res.getErrorCode());

        verify(sessionPort).findByToken(token);
    }

    @Test
    void validSession_returnsSession() {
        SessionToken token = SessionToken.parse("t");

        Instant createdAt = Instant.now().minusSeconds(10);
        Instant expiresAt = Instant.now().plusSeconds(3600);
        Session session = new Session(UserId.newId(), token, createdAt, expiresAt, SessionId.newId());

        when(sessionPort.findByToken(token)).thenReturn(new SingleResult<>(session));

        SingleResult<Session> res = service.getSession(token);

        assertFalse(res.hasError());
        assertFalse(res.isEmpty());
        assertNotNull(res.getResult());
        assertEquals(token, res.getResult().getToken());

        verify(sessionPort).findByToken(token);
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
