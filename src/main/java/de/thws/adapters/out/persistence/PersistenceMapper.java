package de.thws.adapters.out.persistence;

import de.thws.adapters.out.persistence.entity.DBLogEntry;
import de.thws.adapters.out.persistence.entity.DBSession;
import de.thws.adapters.out.persistence.entity.DBUpload;
import de.thws.adapters.out.persistence.entity.DBUser;
import de.thws.adapters.out.persistence.entity.DBView;
import de.thws.application.domain.models.*;

import java.util.UUID;

public class PersistenceMapper {
    public static DBUser toDbUser(User user) {
        return new DBUser(
                user.getId().value(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getCreatedAt()
        );
    }

    public static User toDomainUser(DBUser db) {
        return new User(
                new UserId(db.getId()),
                db.getUsername(),
                db.getPasswordHash(),
                db.getCreatedAt()
        );
    }

    public static DBSession toDbSession(Session session) {
        return new DBSession(
                session.getId().value(),
                session.getToken().value(),
                session.getUserId().value(),
                session.getCreatedAt(),
                session.getExpiresAt()
        );
    }

    public static Session toDomainSession(DBSession dbSession) {
        return new Session(
                new UserId(dbSession.getUserId()),
                new SessionToken(dbSession.getToken()),
                dbSession.getCreatedAt(),
                dbSession.getExpiresAt(),
                new SessionId(dbSession.getId())
        );
    }

    public static DBUpload toDbUpload(Upload upload) {
        // content/sizeBytes werden separat im Adapter via saveContent gesetzt
        return new DBUpload(
                upload.getId().value(),
                upload.getOwnerUserId().value(),
                upload.getSessionId().value(),
                upload.getFilename(),
                upload.getPurpose(),
                upload.getCreatedAt(),
                upload.getExpiresAt(),
                upload.getViewLimit(),
                upload.getViewCount()
        );
    }

    public static Upload toDomainUpload(DBUpload db) {
        return new Upload(
                new UserId(db.getOwnerUserId()),
                new UploadId(db.getId()),
                new SessionId(db.getSessionId()),
                db.getPurpose(),
                db.getCreatedAt(),
                db.getExpiresAt(),
                db.getViewLimit(),
                db.getViewCount(),
                db.getFilename()
        );
    }

    public static DBView toDbView(View view) {
        return new DBView(
                UUID.randomUUID(),
                view.getUserId().value(),
                view.getUploadId().value(),
                view.getTimestamp()
        );
    }

    public static DBLogEntry toDbLogEntry(LogEntry entry) {
        UUID userId = (entry.getUserId() == null) ? null : entry.getUserId().value();
        UUID sessionId = (entry.getSessionId() == null) ? null : entry.getSessionId().value();
        UUID uploadId = (entry.getUploadId() == null) ? null : entry.getUploadId().value();

        return new DBLogEntry(
                UUID.randomUUID(),
                userId,
                sessionId,
                uploadId,
                entry.getTimestamp(),
                entry.getAction(),
                entry.getReason()
        );
    }

}
