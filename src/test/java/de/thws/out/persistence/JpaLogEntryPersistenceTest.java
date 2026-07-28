package de.thws.out.persistence;

import de.thws.adapters.out.persistence.JpaPersistenceAdapter;
import de.thws.application.domain.models.*;
import de.thws.adapters.out.persistence.entity.DBLogEntry;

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
public class JpaLogEntryPersistenceTest {

    @Inject
    JpaPersistenceAdapter persistence;

    @Inject
    EntityManager em;

    @BeforeEach
    @Transactional
    void cleanup() {
        // Reihenfolge wegen FK Constraints
        em.createQuery("delete from DBView").executeUpdate();
        em.createQuery("delete from DBLogEntry").executeUpdate();
        em.createQuery("delete from DBUpload").executeUpdate();
        em.createQuery("delete from DBSession").executeUpdate();
        em.createQuery("delete from DBUser").executeUpdate();
    }

    @Test
    void append_persistsLogEntry() {
        // Arrange
        UserId uid = UserId.newId();
        Instant now = Instant.now();

        assertFalse(persistence.save(new User(uid, "alice", "hash", now)).hasError());

        Session session = new Session(
                uid,
                SessionToken.parse("tok-log-1"),
                now,
                now.plusSeconds(3600),
                SessionId.newId() // FIX: darf nicht null sein
        );
        assertFalse(persistence.save(session).hasError());

        Upload upload = new Upload(
                uid,
                UploadId.newId(),
                session.getId(),
                "purpose",
                now,
                now.plusSeconds(3600),
                10,
                0,
                "file.txt"
        );
        assertFalse(persistence.save(upload).hasError());

        long before = em.createQuery("select count(l) from DBLogEntry l", Long.class).getSingleResult();

        LogEntry entry = new LogEntry(
                uid,                // FIX: darf nicht null sein (Mapper erwartet .value())
                session.getId(),     // FIX: darf nicht null sein
                upload.getId(),      // FIX: darf nicht null sein
                now,
                "UPLOAD",
                "ok"
        );

        // Act
        var res = persistence.append(entry);

        // Assert
        assertNotNull(res);
        assertFalse(res.hasError());

        long after = em.createQuery("select count(l) from DBLogEntry l", Long.class).getSingleResult();
        assertEquals(before + 1, after);
    }

    @Test
    void deleteExpiredLogs_deletesOnlyOlderThanCutoff() {
        // Arrange
        UserId uid = UserId.newId();
        Instant now = Instant.now();

        assertFalse(persistence.save(new User(uid, "alice", "hash", now)).hasError());

        Session session = new Session(
                uid,
                SessionToken.parse("tok-log-2"),
                now,
                now.plusSeconds(3600),
                SessionId.newId() // FIX: darf nicht null sein
        );
        assertFalse(persistence.save(session).hasError());

        Upload upload = new Upload(
                uid,
                UploadId.newId(),
                session.getId(),
                "purpose",
                now,
                now.plusSeconds(3600),
                10,
                0,
                "file.txt"
        );
        assertFalse(persistence.save(upload).hasError());

        Instant oldTs = now.minus(10, ChronoUnit.DAYS);
        Instant newTs = now.minus(1, ChronoUnit.DAYS);

        assertFalse(persistence.append(new LogEntry(uid, session.getId(), upload.getId(), oldTs, "UPLOAD", "old")).hasError());
        assertFalse(persistence.append(new LogEntry(uid, session.getId(), upload.getId(), newTs, "UPLOAD", "new")).hasError());

        long before = em.createQuery("select count(l) from DBLogEntry l", Long.class).getSingleResult();
        assertEquals(2, before);

        Instant cutoff = now.minus(2, ChronoUnit.DAYS);

        // Act
        var res = persistence.deleteExpiredLogs(cutoff);

        // Assert
        assertNotNull(res);
        assertFalse(res.hasError());

        long after = em.createQuery("select count(l) from DBLogEntry l", Long.class).getSingleResult();
        assertEquals(1, after);

        long remainingOld = em.createQuery(
                        "select count(l) from DBLogEntry l where l.timestamp < :cutoff", Long.class)
                .setParameter("cutoff", cutoff)
                .getSingleResult();
        assertEquals(0, remainingOld);
    }
}
