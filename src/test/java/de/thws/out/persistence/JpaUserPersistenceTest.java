package de.thws.out.persistence;

import de.thws.adapters.out.persistence.JpaPersistenceAdapter;
import de.thws.adapters.out.persistence.entity.*;
import de.thws.application.domain.models.User;
import de.thws.application.domain.models.UserId;
import de.thws.application.domain.result.ErrorCode;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class JpaUserPersistenceTest {

    @Inject
    JpaPersistenceAdapter persistence; // implements UserPersistencePort

    @Inject
    EntityManager em;

    @BeforeEach
    @Transactional
    void cleanup() {
        // order matters because of relations (sessions/uploads/views/logs)
        em.createQuery("delete from DBView").executeUpdate();
        em.createQuery("delete from DBLogEntry").executeUpdate();
        em.createQuery("delete from DBUpload").executeUpdate();
        em.createQuery("delete from DBSession").executeUpdate();
        em.createQuery("delete from DBUser").executeUpdate();
    }

    @Test
    void save_thenFindById_returnsUser() {
        User u = new User(UserId.newId(), "alice", "hash1", Instant.now());

        var saveRes = persistence.save(u);
        assertFalse(saveRes.hasError());
        assertNotNull(saveRes.getResult());

        var findRes = persistence.findById(u.getId());
        assertFalse(findRes.hasError());
        assertFalse(findRes.isEmpty());

        User loaded = findRes.getResult();
        assertEquals(u.getId().value(), loaded.getId().value());
        assertEquals("alice", loaded.getUsername());
        assertEquals("hash1", loaded.getPasswordHash());
        assertNotNull(loaded.getCreatedAt());
    }

    @Test
    void findById_unknown_returnsEmptyNoError() {
        var res = persistence.findById(UserId.newId());
        assertFalse(res.hasError());
        assertTrue(res.isEmpty());
    }

    @Test
    void save_thenFindByUsername_returnsUser() {
        User u = new User(UserId.newId(), "bob", "hashX", Instant.now());
        assertFalse(persistence.save(u).hasError());

        var res = persistence.findByUsername("bob");
        assertFalse(res.hasError());
        assertFalse(res.isEmpty());

        assertEquals(u.getId().value(), res.getResult().getId().value());
        assertEquals("bob", res.getResult().getUsername());
    }

    @Test
    void existsByUsername_true_afterSave_false_before() {
        var before = persistence.existsByUsername("carol");
        assertFalse(before.hasError());
        assertFalse(before.isEmpty());
        assertEquals(false, before.getResult());

        User u = new User(UserId.newId(), "carol", "hashC", Instant.now());
        assertFalse(persistence.save(u).hasError());

        var after = persistence.existsByUsername("carol");
        assertFalse(after.hasError());
        assertEquals(true, after.getResult());
    }

    @Test
    void save_sameId_updatesPasswordHash_viaMerge() {
        UserId id = UserId.newId();

        User u1 = new User(id, "dave", "hash1", Instant.now());
        assertFalse(persistence.save(u1).hasError());

        // merge with same PK -> update row
        User u2 = new User(id, "dave", "hash2", u1.getCreatedAt());
        assertFalse(persistence.save(u2).hasError());

        var loaded = persistence.findById(id);
        assertFalse(loaded.hasError());
        assertEquals("hash2", loaded.getResult().getPasswordHash());
    }

    @Test
    void save_duplicateUsername_returnsPersistenceError() {
        User u1 = new User(UserId.newId(), "eve", "h1", Instant.now());
        User u2 = new User(UserId.newId(), "eve", "h2", Instant.now());

        assertFalse(persistence.save(u1).hasError());

        var res2 = persistence.save(u2);
        assertTrue(res2.hasError());
        assertEquals(ErrorCode.PERSISTENCE_ERROR, res2.getErrorCode());
    }
}
