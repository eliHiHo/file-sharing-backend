package de.thws.application.usecase;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.models.User;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.SingleResult;
import de.thws.application.domain.security.PasswordHasher;
import de.thws.application.port.out.UserPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegisterUserUseCaseTest {

    private ApplicationService service;

    private PasswordHasher passwordHasher;
    private UserPersistencePort userPort;

    @BeforeEach
    void setup() throws Exception {
        service = new ApplicationService();

        passwordHasher = mock(PasswordHasher.class);
        userPort = mock(UserPersistencePort.class);

        inject(service, "passwordHasher", passwordHasher);
        inject(service, "userPort", userPort);
    }

    @Test
    void usernameBlank_returnsBadRequest() {
        SingleResult<User> res = service.registerUser("   ", "pw");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(userPort, passwordHasher);
    }

    @Test
    void passwordBlank_returnsBadRequest() {
        SingleResult<User> res = service.registerUser("alice", "   ");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.BAD_REQUEST, res.getErrorCode());

        verifyNoInteractions(userPort, passwordHasher);
    }

    @Test
    void existsCheckFails_returnsThatError() {
        SingleResult<Boolean> existsErr = new SingleResult<>();
        existsErr.setError(ErrorCode.PERSISTENCE_ERROR, "db down");
        when(userPort.existsByUsername("alice")).thenReturn(existsErr);

        SingleResult<User> res = service.registerUser("alice", "pw");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(userPort).existsByUsername("alice");
        verifyNoInteractions(passwordHasher);
    }

    @Test
    void usernameAlreadyExists_returnsUsernameAlreadyExists() {
        when(userPort.existsByUsername("alice")).thenReturn(new SingleResult<>(true));

        SingleResult<User> res = service.registerUser("alice", "pw");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.USERNAME_ALREADY_EXISTS, res.getErrorCode());

        verify(userPort).existsByUsername("alice");
        verifyNoInteractions(passwordHasher);
        verify(userPort, never()).save(any());
    }

    @Test
    void saveOk_returnsUser() {
        when(userPort.existsByUsername("alice")).thenReturn(new SingleResult<>(false));
        when(passwordHasher.hash("pw")).thenReturn("hash");

        User saved = User.createNew("alice", "hash");
        when(userPort.save(any(User.class))).thenReturn(new SingleResult<>(saved));

        SingleResult<User> res = service.registerUser("alice", "pw");

        assertFalse(res.hasError());
        assertFalse(res.isEmpty());
        assertNotNull(res.getResult());
        assertEquals("alice", res.getResult().getUsername());

        verify(userPort).existsByUsername("alice");
        verify(passwordHasher).hash("pw");
        verify(userPort).save(any(User.class));
    }

    @Test
    void saveFails_returnsThatError() {
        when(userPort.existsByUsername("alice")).thenReturn(new SingleResult<>(false));
        when(passwordHasher.hash("pw")).thenReturn("hash");

        SingleResult<User> saveErr = new SingleResult<>();
        saveErr.setError(ErrorCode.PERSISTENCE_ERROR, "save failed");
        when(userPort.save(any(User.class))).thenReturn(saveErr);

        SingleResult<User> res = service.registerUser("alice", "pw");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());

        verify(userPort).save(any(User.class));
    }

    @Test
    void saveEmpty_returnsPersistenceError() {
        when(userPort.existsByUsername("alice")).thenReturn(new SingleResult<>(false));
        when(passwordHasher.hash("pw")).thenReturn("hash");

        when(userPort.save(any(User.class))).thenReturn(new SingleResult<>()); // empty

        SingleResult<User> res = service.registerUser("alice", "pw");

        assertTrue(res.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res.getErrorCode());
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}
