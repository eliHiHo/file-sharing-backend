package de.thws.out.persistence;

import de.thws.adapters.out.persistence.JpaPersistenceAdapter;
import de.thws.application.domain.models.*;
import de.thws.application.domain.result.CollectionResult;
import de.thws.application.domain.result.SingleResult;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class JpaUploadPersistenceTest {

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
    void save_thenFindById_returnsUpload() {
        UserId uid = UserId.newId();
        assertFalse(persistence.save(new User(uid, "alice", "hash", Instant.now())).hasError());

        Instant now = Instant.now();
        Session s = new Session(uid, SessionToken.parse("tok-up-1"), now, now.plusSeconds(3600), SessionId.newId());
        assertFalse(persistence.save(s).hasError());

        Upload up = new Upload(
                uid,
                UploadId.newId(),
                s.getId(),
                "purpose-x",
                now,
                now.plusSeconds(3600),
                7,
                0,
                "hello.txt"
        );

        SingleResult<Upload> saveRes = persistence.save(up);
        assertFalse(saveRes.hasError());
        assertFalse(saveRes.isEmpty());

        SingleResult<Upload> findRes = persistence.findById(up.getId());
        assertFalse(findRes.hasError());
        assertFalse(findRes.isEmpty());

        Upload loaded = findRes.getResult();
        assertEquals(uid.value(), loaded.getOwnerUserId().value());
        assertEquals(s.getId().value(), loaded.getSessionId().value());
        assertEquals("hello.txt", loaded.getFilename());
        assertEquals("purpose-x", loaded.getPurpose());
        assertEquals(7, loaded.getViewLimit());
        assertEquals(0, loaded.getViewCount());
    }

    @Test
    void updateViewCount_updatesValue_andUnknownIdReturnsError() {
        UserId uid = UserId.newId();
        assertFalse(persistence.save(new User(uid, "bob", "hash", Instant.now())).hasError());

        Instant now = Instant.now();
        Session s = new Session(uid, SessionToken.parse("tok-up-2"), now, now.plusSeconds(3600), SessionId.newId());
        assertFalse(persistence.save(s).hasError());

        Upload up = new Upload(uid, UploadId.newId(), s.getId(), "p", now, now.plusSeconds(3600), 10, 0, "a.txt");
        assertFalse(persistence.save(up).hasError());

        var updRes = persistence.updateViewCount(up.getId(), 5);
        assertNotNull(updRes);
        assertFalse(updRes.hasError());

        var reloaded = persistence.findById(up.getId());
        assertFalse(reloaded.hasError());
        assertFalse(reloaded.isEmpty());
        assertEquals(5, reloaded.getResult().getViewCount());

        // unknown
        UploadId unknown = new UploadId(java.util.UUID.randomUUID());
        var updUnknown = persistence.updateViewCount(unknown, 1);
        assertNotNull(updUnknown);
        assertTrue(updUnknown.hasError());
    }

    @Test
    void saveContent_thenOpenContent_returnsSameBytes() throws Exception {
        UserId uid = UserId.newId();
        assertFalse(persistence.save(new User(uid, "carol", "hash", Instant.now())).hasError());

        Instant now = Instant.now();
        Session s = new Session(uid, SessionToken.parse("tok-up-3"), now, now.plusSeconds(3600), SessionId.newId());
        assertFalse(persistence.save(s).hasError());

        Upload up = new Upload(uid, UploadId.newId(), s.getId(), "p", now, now.plusSeconds(3600), 10, 0, "bin.dat");
        assertFalse(persistence.save(up).hasError());

        byte[] payload = "abc123".getBytes(StandardCharsets.UTF_8);

        var saveContentRes = persistence.saveContent(up.getId(), new java.io.ByteArrayInputStream(payload), payload.length);
        assertNotNull(saveContentRes);
        assertFalse(saveContentRes.hasError());

        SingleResult<InputStream> openRes = persistence.openContent(up.getId());
        assertFalse(openRes.hasError());
        assertFalse(openRes.isEmpty());

        byte[] loaded = openRes.getResult().readAllBytes();
        assertArrayEquals(payload, loaded);
    }

    @Test
    void saveContent_sizeMismatch_returnsError() {
        UserId uid = UserId.newId();
        assertFalse(persistence.save(new User(uid, "dave", "hash", Instant.now())).hasError());

        Instant now = Instant.now();
        Session s = new Session(uid, SessionToken.parse("tok-up-4"), now, now.plusSeconds(3600), SessionId.newId());
        assertFalse(persistence.save(s).hasError());

        Upload up = new Upload(uid, UploadId.newId(), s.getId(), "p", now, now.plusSeconds(3600), 10, 0, "x.dat");
        assertFalse(persistence.save(up).hasError());

        byte[] payload = "abcd".getBytes(StandardCharsets.UTF_8);

        var res = persistence.saveContent(up.getId(), new java.io.ByteArrayInputStream(payload), payload.length + 1);
        assertNotNull(res);
        assertTrue(res.hasError());
    }

    @Test
    void findInboxByOwner_pagingAndSearch_works() {
        UserId uid = UserId.newId();
        assertFalse(persistence.save(new User(uid, "eve", "hash", Instant.now())).hasError());

        Instant base = Instant.now();
        Session s = new Session(uid, SessionToken.parse("tok-up-5"), base, base.plusSeconds(3600), SessionId.newId());
        assertFalse(persistence.save(s).hasError());

        // 3 uploads with different createdAt (ordering: desc)
        Upload u1 = new Upload(uid, UploadId.newId(), s.getId(), "p", base.minusSeconds(30), base.plusSeconds(9999), 10, 0, "alpha.txt");
        Upload u2 = new Upload(uid, UploadId.newId(), s.getId(), "p", base.minusSeconds(20), base.plusSeconds(9999), 10, 0, "bravo.txt");
        Upload u3 = new Upload(uid, UploadId.newId(), s.getId(), "p", base.minusSeconds(10), base.plusSeconds(9999), 10, 0, "charlie.log");

        assertFalse(persistence.save(u1).hasError());
        assertFalse(persistence.save(u2).hasError());
        assertFalse(persistence.save(u3).hasError());

        // page size 2 -> should return newest first: u3, u2
        CollectionResult<Upload> p0 = persistence.findInboxByOwner(uid, 0, 2, null);
        assertFalse(p0.hasError());
        assertEquals(2, p0.getItems().size());
        assertEquals(u3.getId().value(), p0.getItems().get(0).getId().value());
        assertEquals(u2.getId().value(), p0.getItems().get(1).getId().value());

        // next page -> u1
        CollectionResult<Upload> p1 = persistence.findInboxByOwner(uid, 2, 2, null);
        assertFalse(p1.hasError());
        assertEquals(1, p1.getItems().size());
        assertEquals(u1.getId().value(), p1.getItems().get(0).getId().value());

        // search "log" -> only charlie.log
        CollectionResult<Upload> sres = persistence.findInboxByOwner(uid, 0, 20, "LoG");
        assertFalse(sres.hasError());
        assertEquals(1, sres.getItems().size());
        assertEquals(u3.getId().value(), sres.getItems().get(0).getId().value());
    }

    @Test
    void deleteExpiredUploads_deletesOnlyExpired_andAlsoDeletesViews() {
        UserId uid = UserId.newId();
        assertFalse(persistence.save(new User(uid, "frank", "hash", Instant.now())).hasError());

        Instant now = Instant.now();
        Session s = new Session(uid, SessionToken.parse("tok-up-6"), now, now.plusSeconds(3600), SessionId.newId());
        assertFalse(persistence.save(s).hasError());

        Upload expired = new Upload(uid, UploadId.newId(), s.getId(), "p", now.minusSeconds(100), now.minusSeconds(1), 10, 0, "old.txt");
        Upload ok = new Upload(uid, UploadId.newId(), s.getId(), "p", now.minusSeconds(100), now.plusSeconds(9999), 10, 0, "new.txt");

        assertFalse(persistence.save(expired).hasError());
        assertFalse(persistence.save(ok).hasError());

        // add a view for expired upload
        assertFalse(persistence.save(new View(uid, expired.getId(), now)).hasError());

        long viewsBefore = em.createQuery("select count(v) from DBView v", Long.class).getSingleResult();
        assertEquals(1L, viewsBefore);

        var del = persistence.deleteExpiredUploads(now);
        assertNotNull(del);
        assertFalse(del.hasError());

        // expired upload gone
        var r1 = persistence.findById(expired.getId());
        assertFalse(r1.hasError());
        assertTrue(r1.isEmpty());

        // ok upload stays
        var r2 = persistence.findById(ok.getId());
        assertFalse(r2.hasError());
        assertFalse(r2.isEmpty());

        // views of expired upload deleted
        long viewsAfter = em.createQuery("select count(v) from DBView v", Long.class).getSingleResult();
        assertEquals(0L, viewsAfter);
    }
}
