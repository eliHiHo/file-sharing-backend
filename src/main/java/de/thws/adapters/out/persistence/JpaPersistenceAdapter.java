package de.thws.adapters.out.persistence;


import de.thws.adapters.out.persistence.entity.*;
import de.thws.application.domain.models.*;
import de.thws.application.domain.result.*;
import de.thws.application.port.out.*;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;

@ApplicationScoped
public class JpaPersistenceAdapter implements
        UserPersistencePort,
        SessionPersistencePort,
        UploadPersistencePort,
        ViewPersistencePort,
        LogEntryPersistencePort {

    @Inject
    private EntityManager em;

    // User Persistence Port

    @Override
    @Transactional
    public SingleResult<User> save(User user) {
        SingleResult<User> res = new SingleResult<>();
        try {
            DBUser db = PersistenceMapper.toDbUser(user);

            // Existiert PK schon? -> UPDATE via merge
            boolean exists = em.find(DBUser.class, user.getId().value()) != null;

            if (exists) {
                em.merge(db);
            } else {
                em.persist(db);
            }

            // Constraints (unique username etc.) direkt auslösen
            em.flush();

            res.setResult(user);
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }




    @Override
    @Transactional
    public SingleResult<User> findById(UserId id) {
        SingleResult<User> res = new SingleResult<>();
        try {
            DBUser db = em.find(DBUser.class, id.value());
            if (db != null) {
                res.setResult(PersistenceMapper.toDomainUser(db));
            }
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public SingleResult<User> findByUsername(String username) {
        SingleResult<User> res = new SingleResult<>();
        try {
            List<DBUser> list = em.createQuery(
                            "select u from DBUser u where u.username = :username",
                            DBUser.class
                    )
                    .setParameter("username", username)
                    .setMaxResults(1)
                    .getResultList();

            if (!list.isEmpty()) {
                res.setResult(PersistenceMapper.toDomainUser(list.get(0)));
            }
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public SingleResult<Boolean> existsByUsername(String username) {
        SingleResult<Boolean> res = new SingleResult<>();
        try {
            Long count = em.createQuery(
                            "select count(u) from DBUser u where u.username = :username",
                            Long.class
                    )
                    .setParameter("username", username)
                    .getSingleResult();

            res.setResult(count != null && count > 0);
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }


    // Session Persistence Port

    @Override
    @Transactional
    public SingleResult<Session> save(Session session) {
        SingleResult<Session> res = new SingleResult<>();
        try {
            DBSession db = PersistenceMapper.toDbSession(session);
            em.merge(db);
            res.setResult(session);
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public SingleResult<Session> findByToken(SessionToken token) {
        SingleResult<Session> res = new SingleResult<>();
        try {
            List<DBSession> list = em.createQuery(
                            "select s from DBSession s where s.token = :token",
                            DBSession.class
                    )
                    .setParameter("token", token.value())
                    .setMaxResults(1)
                    .getResultList();

            if (!list.isEmpty()) {
                res.setResult(PersistenceMapper.toDomainSession(list.get(0)));
            }
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public void deleteById(SessionId id) {
        DBSession db = em.find(DBSession.class, id.value());
        if (db != null) {
            em.remove(db);
        }
    }

    @Override
    @Transactional
    public NoContentResult deleteExpiredSessions(Instant now) {
        NoContentResult res = new NoContentResult();
        try {
            // 1) Subquery: uploads of expired sessions
            // (we repeat it in each query, JPQL has no WITH/CTE)

            // 2) delete views of those uploads
            em.createQuery("""
                        delete from DBView v
                        where v.uploadId in (
                            select u.id from DBUpload u
                            where u.sessionId in (
                                select s.id from DBSession s where s.expiresAt < :now
                            )
                        )
                    """).setParameter("now", now).executeUpdate();

            // 3) delete uploads of expired sessions
            em.createQuery("""
                        delete from DBUpload u
                        where u.sessionId in (
                            select s.id from DBSession s where s.expiresAt < :now
                        )
                    """).setParameter("now", now).executeUpdate();

            // 4) optional: delete expired sessions themselves
            em.createQuery("delete from DBSession s where s.expiresAt < :now")
                    .setParameter("now", now)
                    .executeUpdate();

        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public NoContentResult deleteExpiredUploads(Instant now) {
        NoContentResult res = new NoContentResult();
        try {

            // 1) delete views of expired uploads
            em.createQuery("""
                                delete from DBView v
                                where v.uploadId in (
                                    select u.id from DBUpload u where u.expiresAt < :now
                                )
                            """)
                    .setParameter("now", now)
                    .executeUpdate();

            em.createQuery("delete from DBUpload u where u.expiresAt < :now")
                    .setParameter("now", now)
                    .executeUpdate();

        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }


    // Upload Persistence Port
    @Override
    @Transactional
    public SingleResult<Upload> save(Upload upload) {
        SingleResult<Upload> res = new SingleResult<>();
        try {
            DBUpload db = PersistenceMapper.toDbUpload(upload);
            em.merge(db);
            res.setResult(upload);
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public SingleResult<Upload> findById(UploadId id) {
        SingleResult<Upload> res = new SingleResult<>();
        try {
            DBUpload db = em.find(DBUpload.class, id.value());
            if (db != null) {
                res.setResult(PersistenceMapper.toDomainUpload(db));
            }
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public NoContentResult delete(UploadId id) {
        NoContentResult res = new NoContentResult();
        try {
            DBUpload db = em.find(DBUpload.class, id.value());
            if (db == null) {
                res.setError(ErrorCode.UPLOAD_NOT_FOUND, "upload not found: " + id.value());
                return res;
            }

            em.createQuery("delete from DBView v where v.uploadId = :uid")
                    .setParameter("uid", id.value())
                    .executeUpdate();

            em.remove(db);

        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public NoContentResult updateViewCount(UploadId uploadId, int newViewCount) {
        NoContentResult res = new NoContentResult();
        try {
            int updated = em.createQuery(
                            "update DBUpload u set u.viewCount = :vc where u.id = :id"
                    )
                    .setParameter("vc", newViewCount)
                    .setParameter("id", uploadId.value())
                    .executeUpdate();

            if (updated == 0) {
                res.setError(ErrorCode.UPLOAD_NOT_FOUND, "upload not found: " + uploadId.value());
            }
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public SingleResult<InputStream> openContent(UploadId uploadId) {
        SingleResult<InputStream> res = new SingleResult<>();
        try {
            DBUpload db = em.find(DBUpload.class, uploadId.value());
            if (db != null && db.getContent() != null) {
                res.setResult(new ByteArrayInputStream(db.getContent()));
            }
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Override
    @Transactional
    public CollectionResult<Upload> findInboxByOwner(UserId userId, int offset, int size, String search) {
        if (search == null || search.trim().isEmpty()) {
            CollectionResult<Upload> res = new CollectionResult<>();
            try {
                List<DBUpload> list = em.createQuery(
                                "select u from DBUpload u where u.ownerUserId = :uid order by u.createdAt desc",
                                DBUpload.class
                        )
                        .setParameter("uid", userId.value())
                        .setFirstResult(offset)
                        .setMaxResults(size)
                        .getResultList();
                res.setItems(list.stream().map(PersistenceMapper::toDomainUpload).toList());
            } catch (PersistenceException e) {
                res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
            }
            return res;
        } else {
            CollectionResult<Upload> res = new CollectionResult<>();
            try {
                List<DBUpload> list = em.createQuery(
                                "select u from DBUpload u " +
                                        "where u.ownerUserId = :uid " +
                                        "and lower(u.filename) like :search " +
                                        "order by u.createdAt desc",
                                DBUpload.class
                        )
                        .setParameter("uid", userId.value())
                        .setParameter("search", "%" + search.toLowerCase() + "%")
                        .setFirstResult(offset)
                        .setMaxResults(size)
                        .getResultList();

                res.setItems(list.stream().map(PersistenceMapper::toDomainUpload).toList());
            } catch (PersistenceException e) {
                res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
            }
            return res;
        }

    }

    @Override
    @Transactional
    public NoContentResult saveContent(UploadId uploadId, InputStream content, long sizeBytes) {
        NoContentResult res = new NoContentResult();
        try {
            DBUpload db = em.find(DBUpload.class, uploadId.value());
            if (db == null) {
                res.setError(ErrorCode.UPLOAD_NOT_FOUND, "upload not found: " + uploadId.value());
                return res;
            }

            byte[] bytes = content.readAllBytes();
            long actual = bytes.length;

            if (sizeBytes >= 0 && sizeBytes != actual) {
                res.setError(ErrorCode.BAD_REQUEST, "sizeBytes header does not match actual content size");
                return res;
            }

            db.setContent(bytes);
            db.setSizeBytes(actual); // immer actual speichern

            em.merge(db);
        } catch (Exception e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }


    // View Persistence Port
    @Override
    @Transactional
    public NoContentResult save(View view) {
        NoContentResult res = new NoContentResult();
        try {
            em.persist(PersistenceMapper.toDbView(view));
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }


    // Log Entry Persistence Port
    @Override
    @Transactional
    public NoContentResult append(LogEntry entry) {
        NoContentResult res = new NoContentResult();
        try {
            em.persist(PersistenceMapper.toDbLogEntry(entry));
        } catch (PersistenceException e) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
        }
        return res;
    }

    @Transactional
    @Override
    public NoContentResult deleteExpiredLogs(Instant now) {
            NoContentResult res = new NoContentResult();
            try {
                em.createQuery("delete from DBLogEntry l where l.timestamp < :cutoff")
                        .setParameter("cutoff", now)
                        .executeUpdate();
            } catch (PersistenceException e) {
                res.setError(ErrorCode.PERSISTENCE_ERROR, e.getMessage());
            }
            return res;
    }

}