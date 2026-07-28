package de.thws.application.usecase;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.models.Session;
import de.thws.application.domain.models.User;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.domain.result.SingleResult;
import de.thws.application.domain.security.PasswordHasher;
import de.thws.application.port.out.LogEntryPersistencePort;
import de.thws.application.port.out.SessionPersistencePort;
import de.thws.application.port.out.UserPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CreateSessionUseCaseTest {

    private ApplicationService service;

    private PasswordHasher passwordHasher;
    private UserPersistencePort userPort;
    private SessionPersistencePort sessionPort;
    private LogEntryPersistencePort logPort;

    @BeforeEach
    void setup() throws Exception {
        service = new ApplicationService();

        passwordHasher = mock(PasswordHasher.class);
        userPort = mock(UserPersistencePort.class);
        sessionPort = mock(SessionPersistencePort.class);
        logPort = mock(LogEntryPersistencePort.class);

        inject(service, "passwordHasher", passwordHasher);
        inject(service, "userPort", userPort);
        inject(service, "sessionPort", sessionPort);
        inject(service, "logPort", logPort);

        // TTLs, damit createSession nicht BAD_REQUEST wegen config macht
        injectLong(service, "sessionTtlDefaultSeconds", 3600L);
        injectLong(service, "sessionTtlMaxSeconds", 86400L);
    }

    @Test
    void usernameBlank_returnsBadRequest() {
        SingleResult<Session> res = service.createSession("   ", "pw");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(userPort, sessionPort, logPort, passwordHasher);
    }

    @Test
    void passwordBlank_returnsBadRequest() {
        SingleResult<Session> res = service.createSession("alice", "   ");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(userPort, sessionPort, logPort, passwordHasher);
    }

    @Test
    void userNotFound_returnsUnauthorized_invalidCredentials() {
        when(userPort.findByUsername("alice")).thenReturn(new SingleResult<>()); // empty => not found

        SingleResult<Session> res = service.createSession("alice", "pw");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UNAUTHORIZED, res.getErrorCode());

        verify(userPort).findByUsername("alice");
        verifyNoMoreInteractions(userPort);
        verifyNoInteractions(sessionPort, logPort, passwordHasher);
    }

    @Test
    void wrongPassword_returnsUnauthorized() {
        User user = User.createNew("alice", "storedHash");
        when(userPort.findByUsername("alice")).thenReturn(new SingleResult<>(user));
        when(passwordHasher.verify("pw", "storedHash")).thenReturn(false);

        SingleResult<Session> res = service.createSession("alice", "pw");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.UNAUTHORIZED, res.getErrorCode());

        verify(userPort).findByUsername("alice");
        verify(passwordHasher).verify("pw", "storedHash");
        verifyNoInteractions(sessionPort, logPort);
    }

    @Test
    void saveOk_returnsSession_andAppendsLog() {
        User user = User.createNew("alice", "storedHash");
        when(userPort.findByUsername("alice")).thenReturn(new SingleResult<>(user));
        when(passwordHasher.verify("pw", "storedHash")).thenReturn(true);

        // sessionPort.save gibt Session zurück
        when(sessionPort.save(any())).thenAnswer(inv -> new SingleResult<>((Session) inv.getArgument(0)));

        // log append ok
        when(logPort.append(any())).thenReturn(new NoContentResult());

        SingleResult<Session> res = service.createSession("alice", "pw");

        assertFalse(res.hasError());
        assertFalse(res.isEmpty());
        assertNotNull(res.getResult());
        assertNotNull(res.getResult().getToken());

        verify(userPort).findByUsername("alice");
        verify(passwordHasher).verify("pw", "storedHash");
        verify(sessionPort).save(any(Session.class));
        verify(logPort).append(any());
    }

    @Test
    void saveOk_butLogAppendFails_returnsError() {
        User user = User.createNew("alice", "storedHash");
        when(userPort.findByUsername("alice")).thenReturn(new SingleResult<>(user));
        when(passwordHasher.verify("pw", "storedHash")).thenReturn(true);

        when(sessionPort.save(any())).thenAnswer(inv -> new SingleResult<>((Session) inv.getArgument(0)));

        NoContentResult logFail = new NoContentResult();
        logFail.setError(ErrorCode.PERSISTENCE_ERROR, "log failed");
        when(logPort.append(any())).thenReturn(logFail);

        SingleResult<Session> res = service.createSession("alice", "pw");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(logPort).append(any());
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
