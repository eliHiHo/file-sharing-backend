package de.thws.out.persistence;

import de.thws.adapters.out.persistence.JpaPersistenceAdapter;
import de.thws.application.domain.models.*;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.domain.result.SingleResult;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class JpaSessionPersistenceTest {

    @Inject
    JpaPersistenceAdapter persistence;

    @Inject
    EntityManager em;

    @BeforeEach
    @Transactional
    void cleanup() {
        em.createQuery("delete from DBView").executeUpdate();
        em.createQuery("delete from DBLogEntry").executeUpdate();
        em.createQuery("delete from DBUpload").executeUpdate();
        em.createQuery("delete from DBSession").executeUpdate();
        em.createQuery("delete from DBUser").executeUpdate();
    }

    @Test
    void save_thenFindByToken_returnsSession() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        // user (FK)
        UserId uid = UserId.newId();
        User u = new User(uid, "alice", "hash", now);
        assertFalse(persistence.save(u).hasError());

        SessionToken token = SessionToken.parse("tok1");
        Instant createdAt = now;
        Instant expiresAt = now.plusSeconds(3600);

        // Optional: wenn ihr Factory habt -> Session.createNew(...)
        Session s = new Session(uid, token, createdAt, expiresAt, SessionId.newId());

        SingleResult<Session> saveRes = persistence.save(s);
        assertFalse(saveRes.hasError());
        assertFalse(saveRes.isEmpty());

        SingleResult<Session> findRes = persistence.findByToken(token);
        assertFalse(findRes.hasError());
        assertFalse(findRes.isEmpty());

        Session loaded = findRes.getResult();
        assertEquals(uid.value(), loaded.getUserId().value());
        assertEquals(token.value(), loaded.getToken().value());

        // Precision-safe
        assertEquals(expiresAt, loaded.getExpiresAt());
        assertEquals(createdAt, loaded.getCreatedAt());
    }

    @Test
    void findByToken_unknown_returnsEmptyNoError() {
        SessionToken token = SessionToken.parse("does-not-exist");
        SingleResult<Session> res = persistence.findByToken(token);

        assertFalse(res.hasError());
        assertTrue(res.isEmpty());
    }

    @Test
    void deleteExpiredSessions_deletesOnlyExpired() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        // user
        UserId uid = UserId.newId();
        User u = new User(uid, "bob", "hash", now);
        assertFalse(persistence.save(u).hasError());

        SessionToken expiredTok = SessionToken.parse("expired");
        Session expired = new Session(
                uid,
                expiredTok,
                now.minusSeconds(5000),
                now.minusSeconds(10),
                SessionId.newId()
        );
        assertFalse(persistence.save(expired).hasError());

        SessionToken okTok = SessionToken.parse("ok");
        Session ok = new Session(
                uid,
                okTok,
                now.minusSeconds(10),
                now.plusSeconds(5000),
                SessionId.newId()
        );
        assertFalse(persistence.save(ok).hasError());

        NoContentResult delRes = persistence.deleteExpiredSessions(now);
        assertNotNull(delRes);
        assertFalse(delRes.hasError());

        // expired weg
        var r1 = persistence.findByToken(expiredTok);
        assertFalse(r1.hasError());
        assertTrue(r1.isEmpty());

        // ok bleibt
        var r2 = persistence.findByToken(okTok);
        assertFalse(r2.hasError());
        assertFalse(r2.isEmpty());
    }
}
