package de.thws.out.persistence;

import de.thws.adapters.out.persistence.JpaPersistenceAdapter;
import de.thws.application.domain.models.*;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class JpaViewPersistenceTest {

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
    void save_persistsView() {
        UserId uid = UserId.newId();
        assertFalse(persistence.save(new User(uid, "alice", "hash", Instant.now())).hasError());

        Instant now = Instant.now();
        Session s = new Session(uid, SessionToken.parse("tok-view-1"), now, now.plusSeconds(3600), SessionId.newId());
        assertFalse(persistence.save(s).hasError());

        Upload up = new Upload(uid, UploadId.newId(), s.getId(), "p", now, now.plusSeconds(3600), 10, 0, "v.txt");
        assertFalse(persistence.save(up).hasError());

        long before = em.createQuery("select count(v) from DBView v", Long.class).getSingleResult();

        var res = persistence.save(new View(uid, up.getId(), now.plusSeconds(1)));

        assertNotNull(res);
        assertFalse(res.hasError());

        long after = em.createQuery("select count(v) from DBView v", Long.class).getSingleResult();
        assertEquals(before + 1, after);
    }
}
