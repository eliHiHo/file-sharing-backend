package de.thws.application.domain;


import de.thws.application.domain.models.*;
import de.thws.application.domain.result.CollectionResult;
import de.thws.application.domain.result.ErrorCode;
import de.thws.application.domain.result.NoContentResult;
import de.thws.application.domain.result.SingleResult;
import de.thws.application.port.in.*;
import de.thws.application.port.out.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;

import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
public class ApplicationService implements
        RegisterUserUseCase,
        CreateSessionUseCase,
        GetSessionUseCase,
        UploadFileUseCase,
        DownloadFileUseCase,
        DeleteFileUseCase,
        ListInboxUseCase,
        GetFileMetadataUseCase,
        CleanupExpiredSessionsUseCase,
        CleanupExpiredUploadsUseCase ,
        PatchUploadUseCase,
        CleanupExpiredLogsUseCase {

    @Inject
    de.thws.application.domain.security.PasswordHasher passwordHasher;
    @Inject
    UserPersistencePort userPort;
    @Inject
    SessionPersistencePort sessionPort;
    @Inject
    UploadPersistencePort uploadPort;
    @Inject
    ViewPersistencePort viewPort;
    @Inject
    LogEntryPersistencePort logPort;

    @Inject
    @ConfigProperty(name = "application.session.ttl.default.seconds", defaultValue = "3600")
    public long sessionTtlDefaultSeconds;

    @Inject
    @ConfigProperty(name = "application.session.ttl.max.seconds", defaultValue = "86400")
    public long sessionTtlMaxSeconds;

    @Inject
    @ConfigProperty(name = "application.upload.ttl.default.seconds", defaultValue = "3600")
    public long uploadTtlDefaultSeconds;

    @Inject
    @ConfigProperty(name = "application.upload.ttl.max.seconds", defaultValue = "86400")
    public long uploadTtlMaxSeconds;

    @Inject
    @ConfigProperty(name = "application.log.ttl.default.seconds", defaultValue = "86400")

    @Override
    public NoContentResult cleanupExpiredSessions() {
        Instant now = Instant.now();

        // 1) cleanup expired sessions (incl. uploads + views)
        NoContentResult res = sessionPort.deleteExpiredSessions(now);
        if (res.hasError()) {
            return res;
        }

        // 2) log cleanup run (audit, one entry per run)
        NoContentResult logRes = logPort.append(
                LogEntry.create(
                        null,
                        null,
                        null,
                        "SESSION_CLEANUP_RUN",
                        "Expired sessions cleanup executed"
                )
        );

        if (logRes.hasError()) {
            return logRes;
        }

        return res;
    }


    @Override
    public NoContentResult cleanupExpiredUploads() {
        Instant now = Instant.now();

        NoContentResult res = uploadPort.deleteExpiredUploads(now);
        if (res.hasError()) {
            return res;
        }

        NoContentResult logRes = logPort.append(
                LogEntry.create(
                        null,
                        null,
                        null,
                        "UPLOAD_CLEANUP_RUN",
                        "Expired uploads cleanup executed"
                )
        );

        if (logRes.hasError()) {
            return logRes;
        }

        return res;
    }


    private SingleResult<Session> requireValidSession(SessionToken token, Instant now) {
        SingleResult<Session> result = new SingleResult<>();

        if (token == null) {
            result.setError(ErrorCode.INVALID_SESSION_TOKEN, "missing bearer token");
            return result;
        }

        SingleResult<Session> sessionRes = sessionPort.findByToken(token);

        if (sessionRes.hasError()) {
            result.setError(sessionRes.getErrorCode(), sessionRes.getErrorMessage());
            return result;
        }

        if (sessionRes.isEmpty()) {
            result.setError(ErrorCode.SESSION_NOT_FOUND, "invalid bearer token");
            return result;
        }

        Session session = sessionRes.getResult();

        if (session.isExpired(now)) {
            result.setError(ErrorCode.SESSION_EXPIRED, "bearer token expired");
            return result;
        }

        return new SingleResult<>(session);
    }

    @Override
    public NoContentResult deleteFile(SessionToken sessionToken, UploadId uploadId) {
        NoContentResult res = new NoContentResult();
        Instant now = Instant.now();

        // 1) Validate (nur das, was nicht im Helper steckt)
        if (uploadId == null) {
            res.setError(ErrorCode.BAD_REQUEST, "uploadId must not be null");
            return res;
        }

        // 2) Session prüfen (zentral)
        SingleResult<Session> sessionRes = requireValidSession(sessionToken, now);
        if (sessionRes.hasError()) {
            res.setError(sessionRes.getErrorCode(), sessionRes.getErrorMessage());
            return res;
        }
        Session session = sessionRes.getResult();

        // 3) Upload laden
        SingleResult<Upload> uploadRes = uploadPort.findById(uploadId);
        if (uploadRes.hasError()) {
            res.setError(uploadRes.getErrorCode(), uploadRes.getErrorMessage());
            return res;
        }
        if (uploadRes.isEmpty()) {
            res.setError(ErrorCode.UPLOAD_NOT_FOUND, "upload not found: " + uploadId);
            return res;
        }

        Upload upload = uploadRes.getResult();

        // 4) Access prüfen (Upload gehört zum User der Session)
        if (!upload.getOwnerUserId().equals(session.getUserId())) {
            res.setError(ErrorCode.UPLOAD_ACCESS_DENIED, "upload does not belong to this user");
            return res;
        }

        // 4b) Expiry prüfen (wie im Download)
        if (upload.isExpired(now)) {
            res.setError(ErrorCode.UPLOAD_EXPIRED, "upload expired");
            return res;
        }



        // 5) Delete (metadata + content je nach Adapter-Implementierung)
        NoContentResult delRes = uploadPort.delete(uploadId);
        if (delRes.hasError()) {
            res.setError(delRes.getErrorCode(), delRes.getErrorMessage());
            return res;
        }

        // 6) Audit log (hart prüfen)
        NoContentResult logRes = logPort.append(LogEntry.create(
                session.getUserId(),
                session.getId(),
                upload.getId(),
                "DELETE_UPLOAD",
                "User deleted upload"
        ));
        if (logRes.hasError()) {
            res.setError(logRes.getErrorCode(), logRes.getErrorMessage());
            return res;
        }

        return res; // success
    }


    @Override
    public SingleResult<InputStream> downloadFile(SessionToken sessionToken, UploadId uploadId) {
        SingleResult<InputStream> res = new SingleResult<>();
        Instant now = Instant.now();

        // 1) Validate
        if (uploadId == null) {
            res.setError(ErrorCode.BAD_REQUEST, "uploadId must not be null");
            return res;
        }

        // 2) Session prüfen (zentral)
        SingleResult<Session> sessionRes = requireValidSession(sessionToken, now);
        if (sessionRes.hasError()) {
            res.setError(sessionRes.getErrorCode(), sessionRes.getErrorMessage());
            return res;
        }
        Session session = sessionRes.getResult();

        // 3) Upload laden (Metadaten)
        SingleResult<Upload> uploadRes = uploadPort.findById(uploadId);
        if (uploadRes.hasError()) {
            res.setError(uploadRes.getErrorCode(), uploadRes.getErrorMessage());
            return res;
        }
        if (uploadRes.isEmpty()) {
            res.setError(ErrorCode.UPLOAD_NOT_FOUND, "upload not found: " + uploadId);
            return res;
        }

        Upload upload = uploadRes.getResult();

        // 4) Access prüfen (Upload gehört zum User der Session)
        if (!upload.getOwnerUserId().equals(session.getUserId())) {
            res.setError(ErrorCode.UPLOAD_ACCESS_DENIED, "upload does not belong to this user");
            return res;
        }


        // 5) Expiry / ViewLimit prüfen
        if (upload.isExpired(now)) {
            res.setError(ErrorCode.UPLOAD_EXPIRED, "upload expired");
            return res;
        }
        if (upload.isViewLimitReached()) {
            res.setError(ErrorCode.VIEW_LIMIT_REACHED, "view limit reached");
            return res;
        }

        // 6) Content öffnen (damit letzte View noch geliefert werden kann)
        SingleResult<InputStream> contentRes = uploadPort.openContent(uploadId);
        if (contentRes.hasError()) {
            res.setError(contentRes.getErrorCode(), contentRes.getErrorMessage());
            return res;
        }
        if (contentRes.isEmpty()) {
            res.setError(ErrorCode.UPLOAD_NOT_FOUND, "upload content missing: " + uploadId);
            return res;
        }

        // 7) View registrieren (Domain + Persistence)
        upload.registerView(now);

        // 7a) viewCount persistieren (nicht silent!)
        NoContentResult updateCountRes = uploadPort.updateViewCount(uploadId, upload.getViewCount());
        if (updateCountRes.hasError()) {
            res.setError(updateCountRes.getErrorCode(), updateCountRes.getErrorMessage());
            return res;
        }

        // 7b) View-Record speichern
        NoContentResult viewRes = viewPort.save(View.create(session.getUserId(), uploadId));
        if (viewRes.hasError()) {
            res.setError(viewRes.getErrorCode(), viewRes.getErrorMessage());
            return res;
        }

        // 7c) Download-Log
        NoContentResult logRes = logPort.append(LogEntry.create(
                session.getUserId(),
                session.getId(),
                uploadId,
                "DOWNLOAD_UPLOAD",
                "User downloaded upload"
        ));
        if (logRes.hasError()) {
            res.setError(logRes.getErrorCode(), logRes.getErrorMessage());
            return res;
        }

        // 8) Auto-delete wenn Limit nach dieser View erreicht ist
        if (upload.isViewLimitReached()) {

            // 8a) Auto-delete Log (nicht silent)
            NoContentResult autoLogRes = logPort.append(LogEntry.create(
                    session.getUserId(),
                    session.getId(),
                    uploadId,
                    "AUTO_DELETE",
                    "Upload deleted after reaching view limit"
            ));
            if (autoLogRes.hasError()) {
                res.setError(autoLogRes.getErrorCode(), autoLogRes.getErrorMessage());
                return res;
            }

            // 8b) Delete durchführen (Download soll trotzdem funktionieren)
            NoContentResult delRes = uploadPort.delete(uploadId);
            if (delRes.hasError()) {
                // Best-effort: wir sind schon in einem Fehlerfall und wollen die letzte View liefern
                logPort.append(LogEntry.create(
                        session.getUserId(),
                        session.getId(),
                        uploadId,
                        "AUTO_DELETE_FAILED",
                        "Delete after viewLimit failed: " + delRes.getErrorMessage()
                ));
            }
        }

        // 9) letzte View liefern
        return contentRes;
    }


    @Override
    public SingleResult<Session> getSession(SessionToken sessionToken) {
        Instant now = Instant.now();

        return requireValidSession(sessionToken, now);
    }

    @Override
    public CollectionResult<Upload> listInbox(SessionToken token, int offset, int size, String search) {
        CollectionResult<Upload> result = new CollectionResult<>();
        Instant now = Instant.now();

        SingleResult<Session> sessionRes = requireValidSession(token, now);
        if (sessionRes.hasError()) {
            result.setError(sessionRes.getErrorCode(), sessionRes.getErrorMessage());
            return result;
        }

        Session session = sessionRes.getResult();

        CollectionResult<Upload> inboxRes = uploadPort.findInboxByOwner(session.getUserId(), offset, size, search);
        if (inboxRes.hasError()) {
            result.setError(inboxRes.getErrorCode(), inboxRes.getErrorMessage());
            return result;
        }

        return inboxRes;
    }




    @Override
    public SingleResult<User> registerUser(String username, String passwordSecret) {
        SingleResult<User> result = new SingleResult<>();

        // 1) Validate
        if (username == null || username.isBlank()) {
            result.setError(ErrorCode.BAD_REQUEST, "username must not be null or blank");
            return result;
        }
        if (passwordSecret == null || passwordSecret.isBlank()) {
            result.setError(ErrorCode.BAD_REQUEST, "passwordSecret must not be null or blank");
            return result;
        }

        // 2) Check if username already exists
        SingleResult<Boolean> existsRes = userPort.existsByUsername(username);

        if (existsRes.hasError()) {
            result.setError(existsRes.getErrorCode(), existsRes.getErrorMessage());
            return result;
        }

        if (Boolean.TRUE.equals(existsRes.getResult())) {
            result.setError(
                    ErrorCode.USERNAME_ALREADY_EXISTS,
                    "username already exists: " + username
            );
            return result;
        }


        // 3) Create User
        String passwordHash = passwordHasher.hash(passwordSecret);
        User user = User.createNew(username, passwordHash);

        // 4) Save User (nicht silent)
        SingleResult<User> saveRes = userPort.save(user);
        if (saveRes.hasError()) {
            result.setError(saveRes.getErrorCode(), saveRes.getErrorMessage());
            return result;
        }
        if (saveRes.isEmpty()) {
            result.setError(ErrorCode.PERSISTENCE_ERROR, "user could not be saved");
            return result;
        }

        return saveRes;
    }

    @Override
    public SingleResult<Upload> uploadFile(
            SessionToken token,
            String filename,
            InputStream content,
            long sizeBytes,
            String purpose,
            Instant expiresAt,
            int viewLimit
    ) {
        SingleResult<Upload> result = new SingleResult<>();
        Instant now = Instant.now();

        // 1) Validate basic inputs (ohne token-null, das macht der Helper)
        if (filename == null || filename.isBlank()) {
            result.setError(ErrorCode.BAD_REQUEST, "filename must not be null or blank");
            return result;
        }
        if (content == null) {
            result.setError(ErrorCode.BAD_REQUEST, "content must not be null");
            return result;
        }
        if (sizeBytes <= 0) {
            result.setError(ErrorCode.BAD_REQUEST, "sizeBytes must be > 0");
            return result;
        }
        if (viewLimit < 0) { // 0 = unlimited
            result.setError(ErrorCode.BAD_REQUEST, "viewLimit must be >= 0");
            return result;
        }

        // 1b) Resolve expiresAt: allow null => default ttl
        Duration uploadDefaultTtl = Duration.ofSeconds(uploadTtlDefaultSeconds);
        Duration uploadMaxTtl = Duration.ofSeconds(uploadTtlMaxSeconds);

        if (uploadDefaultTtl.isZero() || uploadDefaultTtl.isNegative()) {
            result.setError(ErrorCode.BAD_REQUEST, "upload default ttl must be > 0");
            return result;
        }
        if (uploadMaxTtl.isZero() || uploadMaxTtl.isNegative()) {
            result.setError(ErrorCode.BAD_REQUEST, "upload max ttl must be > 0");
            return result;
        }
        if (uploadDefaultTtl.compareTo(uploadMaxTtl) > 0) {
            result.setError(ErrorCode.BAD_REQUEST, "upload default ttl exceeds upload max ttl");
            return result;
        }

        Instant effectiveExpiresAt = expiresAt;
        if (effectiveExpiresAt == null) {
            effectiveExpiresAt = now.plus(uploadDefaultTtl);
        } else {
            if (!effectiveExpiresAt.isAfter(now)) {
                result.setError(ErrorCode.BAD_REQUEST, "expiresAt must be in the future");
                return result;
            }
        }

        Instant latestAllowedExpiry = now.plus(uploadMaxTtl);
        if (effectiveExpiresAt.isAfter(latestAllowedExpiry)) {
            result.setError(ErrorCode.BAD_REQUEST, "expiresAt exceeds maximum allowed upload lifetime");
            return result;
        }

        // 2) Session prüfen (zentral)
        SingleResult<Session> sessionRes = requireValidSession(token, now);
        if (sessionRes.hasError()) {
            result.setError(sessionRes.getErrorCode(), sessionRes.getErrorMessage());
            return result;
        }
        Session session = sessionRes.getResult();

        // 3) Domain Upload erzeugen
        Upload upload = Upload.createNew(
                session.getUserId(),
                session.getId(),
                purpose,
                effectiveExpiresAt,
                viewLimit,
                filename
        );

        // 4) Metadata persistieren
        SingleResult<Upload> saveMetaRes = uploadPort.save(upload);
        if (saveMetaRes.hasError()) {
            result.setError(saveMetaRes.getErrorCode(), saveMetaRes.getErrorMessage());
            return result;
        }
        if (saveMetaRes.isEmpty()) {
            result.setError(ErrorCode.PERSISTENCE_ERROR, "upload could not be saved");
            return result;
        }

        Upload saved = saveMetaRes.getResult();

        // 5) Content persistieren
        NoContentResult saveContentRes = uploadPort.saveContent(saved.getId(), content, sizeBytes);
        if (saveContentRes.hasError()) {
            result.setError(saveContentRes.getErrorCode(), saveContentRes.getErrorMessage());
            return result;
        }

        // 6) Audit log
        NoContentResult logRes = logPort.append(LogEntry.create(
                session.getUserId(),
                session.getId(),
                saved.getId(),
                "UPLOAD_FILE",
                "User uploaded a file"
        ));
        if (logRes.hasError()) {
            result.setError(logRes.getErrorCode(), logRes.getErrorMessage());
            return result;
        }

        return new SingleResult<>(saved);
    }


    @Override
    public SingleResult<Session> createSession(String username, String passwordSecret) {
        SingleResult<Session> result = new SingleResult<>();

        // 0) Validate
        if (username == null || username.isBlank()) {
            result.setError(ErrorCode.BAD_REQUEST, "username must not be null or blank");
            return result;
        }
        if (passwordSecret == null || passwordSecret.isBlank()) {
            result.setError(ErrorCode.BAD_REQUEST, "passwordSecret must not be null or blank");
            return result;
        }

        // 1) User by username
        SingleResult<User> userRes = userPort.findByUsername(username);
        if (userRes.hasError()) {
            result.setError(userRes.getErrorCode(), userRes.getErrorMessage());
            return result;
        }

        // Do not leak whether user exists
        if (userRes.isEmpty()) {
            result.setError(ErrorCode.UNAUTHORIZED, "invalid credentials");
            return result;
        }

        User user = userRes.getResult();

        // 2) Password check
        if (!passwordHasher.verify(passwordSecret, user.getPasswordHash())) {
            result.setError(ErrorCode.UNAUTHORIZED, "invalid credentials");
            return result;
        }

        // 3) Session TTL from config (sanity checks)
        Duration sessionDefaultTtl = Duration.ofSeconds(sessionTtlDefaultSeconds);
        Duration sessionMaxTtl = Duration.ofSeconds(sessionTtlMaxSeconds);

        if (sessionDefaultTtl.isZero() || sessionDefaultTtl.isNegative()) {
            result.setError(ErrorCode.BAD_REQUEST, "session default ttl must be > 0");
            return result;
        }
        if (sessionMaxTtl.isZero() || sessionMaxTtl.isNegative()) {
            result.setError(ErrorCode.BAD_REQUEST, "session max ttl must be > 0");
            return result;
        }
        if (sessionDefaultTtl.compareTo(sessionMaxTtl) > 0) {
            result.setError(ErrorCode.BAD_REQUEST, "session default ttl exceeds session max ttl");
            return result;
        }

        // 4) Create session (always default ttl)
        Session session = Session.createNew(user.getId(), sessionDefaultTtl);

        // 5) Persist session
        SingleResult<Session> savedRes = sessionPort.save(session);
        if (savedRes.hasError() || savedRes.isEmpty()) {
            return savedRes;
        }

        Session saved = savedRes.getResult();

        // 6) Log session creation (audit)
        NoContentResult logRes = logPort.append(
                LogEntry.create(
                        user.getId(),
                        saved.getId(),
                        null,                  // uploadId (none)
                        "SESSION_CREATED",
                        "User created session"
                )
        );

        if (logRes.hasError()) {
            SingleResult<Session> fail = new SingleResult<>();
            fail.setError(logRes.getErrorCode(), logRes.getErrorMessage());
            return fail;
        }

        return savedRes;
    }


    @Override
    public SingleResult<Upload> getFileMetadata(SessionToken sessionToken, UploadId uploadId) {
        SingleResult<Upload> res = new SingleResult<>();
        Instant now = Instant.now();

        // 1) Validate
        if (uploadId == null) {
            res.setError(ErrorCode.BAD_REQUEST, "uploadId must not be null");
            return res;
        }

        // 2) Session prüfen
        SingleResult<Session> sessionRes = requireValidSession(sessionToken, now);
        if (sessionRes.hasError()) {
            res.setError(sessionRes.getErrorCode(), sessionRes.getErrorMessage());
            return res;
        }
        Session session = sessionRes.getResult();

        // 3) Upload laden
        SingleResult<Upload> uploadRes = uploadPort.findById(uploadId);
        if (uploadRes.hasError()) {
            res.setError(uploadRes.getErrorCode(), uploadRes.getErrorMessage());
            return res;
        }
        if (uploadRes.isEmpty()) {
            res.setError(ErrorCode.UPLOAD_NOT_FOUND, "upload not found: " + uploadId);
            return res;
        }

        Upload upload = uploadRes.getResult();

        // 4) TTL/Expiry prüfen
        if (upload.getExpiresAt() != null && upload.getExpiresAt().isBefore(now)) {
            res.setError(ErrorCode.UPLOAD_EXPIRED, "upload expired: " + uploadId);
            return res;
        }

        // 5) Ownership prüfen
        if (!upload.getOwnerUserId().equals(session.getUserId())) {
            res.setError(ErrorCode.UPLOAD_ACCESS_DENIED, "upload does not belong to this user");
            return res;
        }

        // 6) Result setzen
        res.setResult(upload);
        return res;
    }

    @Override
    public SingleResult<Upload> patchFile(SessionToken sessionToken, UploadId uploadId, Long ttlSeconds, Integer viewLimit) {
        SingleResult<Upload> res = new SingleResult<>();
        Instant now = Instant.now();

        // 1) Validate
        if (uploadId == null) {
            res.setError(ErrorCode.BAD_REQUEST, "uploadId must not be null");
            return res;
        }
        if (ttlSeconds == null && viewLimit == null) {
            res.setError(ErrorCode.BAD_REQUEST, "nothing to patch");
            return res;
        }
        if (ttlSeconds != null && ttlSeconds <= 0) {
            res.setError(ErrorCode.BAD_REQUEST, "ttlSeconds must be > 0");
            return res;
        }
        if (viewLimit != null && viewLimit <= 0) {
            res.setError(ErrorCode.BAD_REQUEST, "viewLimit must be > 0");
            return res;
        }

        // 2) Session prüfen
        SingleResult<Session> sessionRes = requireValidSession(sessionToken, now);
        if (sessionRes.hasError()) {
            res.setError(sessionRes.getErrorCode(), sessionRes.getErrorMessage());
            return res;
        }
        Session session = sessionRes.getResult();

        // 3) Upload laden
        SingleResult<Upload> uploadRes = uploadPort.findById(uploadId);
        if (uploadRes.hasError()) {
            res.setError(uploadRes.getErrorCode(), uploadRes.getErrorMessage());
            return res;
        }
        if (uploadRes.isEmpty()) {
            res.setError(ErrorCode.UPLOAD_NOT_FOUND, "upload not found: " + uploadId);
            return res;
        }
        Upload upload = uploadRes.getResult();

        // 4) Expiry prüfen
        if (upload.getExpiresAt() != null && upload.getExpiresAt().isBefore(now)) {
            res.setError(ErrorCode.UPLOAD_EXPIRED, "upload expired: " + uploadId);
            return res;
        }

        // 5) Ownership prüfen
        if (!upload.getOwnerUserId().equals(session.getUserId())) {
            res.setError(ErrorCode.UPLOAD_ACCESS_DENIED, "upload does not belong to this user");
            return res;
        }

        // 6) Patch anwenden
        if (ttlSeconds != null) {
            long ttl = ttlSeconds;

            // clamp auf max ttl (wie bei create)
            if (ttl > uploadTtlMaxSeconds) ttl = uploadTtlMaxSeconds;

            Instant newExpiresAt = now.plusSeconds(ttl);
            upload.setExpiresAt(newExpiresAt);
        }

        if (viewLimit != null) {
            int newViewLimit = viewLimit;

            // optional: mindestens aktueller viewCount + 1 erlauben
            if (newViewLimit <= upload.getViewCount()) {
                res.setError(ErrorCode.BAD_REQUEST, "viewLimit must be > current viewCount");
                return res;
            }

            upload.setViewLimit(newViewLimit); // oder setter
        }

        // 7) Persist
        SingleResult<Upload> saved = uploadPort.save(upload);
        if (saved.hasError()) {
            res.setError(saved.getErrorCode(), saved.getErrorMessage());
            return res;
        }
        if (saved.isEmpty()) {
            res.setError(ErrorCode.PERSISTENCE_ERROR, "save returned empty");
            return res;
        }

        res.setResult(saved.getResult());
        return res;
    }

    @Override
    public NoContentResult cleanupExpiredLogs() {
        return logPort.deleteExpiredLogs(Instant.now());
    }
}
