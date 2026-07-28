package de.thws.adapters.in.api.adapter;

import de.thws.adapters.in.api.exception.DomainErrorException;
import de.thws.adapters.in.api.mapper.ApiMapper;
import de.thws.adapters.in.api.dto.*;

import de.thws.application.domain.ApplicationService;
import de.thws.application.domain.models.*;
import de.thws.application.domain.result.*;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.io.InputStream;
import java.time.Instant;
import java.util.List;

@ApplicationScoped
public class ApplicationServiceAdapter {

    @Inject
    ApplicationService app;   // Core-Service (implementiert die UseCases)

    @Inject
    ApiMapper mapper;         // Domain -> DTO

    // User
    public UserDTO registerUser(String username, String password) {
        SingleResult<User> res = app.registerUser(username, password);
        User user = require(res);
        return mapper.toUserDTO(user);
    }

    // Session
    public SessionDTO createSession(String username, String password) {
        SingleResult<Session> res = app.createSession(username, password);
        Session session = require(res);
        return mapper.toSessionDTO(session);
    }

    public SessionDTO getSession(SessionToken token) {
        SingleResult<Session> res = app.getSession(token);
        Session session = require(res);
        return mapper.toSessionDTO(session);
    }

    // Inbox
    public InboxResponseDTO listInbox(SessionToken token, int offset, int size, String search) {
        CollectionResult<Upload> res = app.listInbox(token, offset, size, search);
        List<Upload> uploads = require(res);
        return mapper.toInboxResponseDTO(uploads);
    }

    // File Upload / Download / Delete
    public UploadDTO uploadFile(
            SessionToken token,
            String filename,
            InputStream content,
            long sizeBytes,
            String purpose,
            Instant expiresAt,
            int viewLimit
    ) {
        SingleResult<Upload> res = app.uploadFile(token, filename, content, sizeBytes, purpose, expiresAt, viewLimit);
        Upload upload = require(res);
        return mapper.toUploadDTO(upload);
    }

    public InputStream downloadFile(SessionToken token, UploadId uploadId) {
        SingleResult<InputStream> res = app.downloadFile(token, uploadId);
        return require(res);
    }

    public void deleteFile(SessionToken token, UploadId uploadId) {
        NoContentResult res = app.deleteFile(token, uploadId);
        require(res);
    }

    public UploadDTO getFileMetadata(SessionToken st, UploadId uploadId) {
        SingleResult<Upload> res = app.getFileMetadata(st, uploadId);
        Upload upload = require(res);
        return mapper.toUploadDTO(upload);
    }


    public UploadDTO patchFile(SessionToken st, UploadId uploadId, UploadPatchDTO body) {
        if (body == null) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST,
                    "body must not be null");
        }
        SingleResult<Upload> res = app.patchFile(st, uploadId, body.ttlSeconds, body.viewLimit);
        Upload upload = require(res);
        return mapper.toUploadDTO(upload);
    }


    // Helpers: Result -> Exception
    private <T> T require(SingleResult<T> res) {
        if (res == null) {
            throw new DomainErrorException(de.thws.application.domain.result.ErrorCode.PERSISTENCE_ERROR,
                    "result must not be null");
        }
        if (res.hasError()) {
            throw new DomainErrorException(res.getErrorCode(), res.getErrorMessage());
        }
        if (res.isEmpty()) {
            throw new DomainErrorException(ErrorCode.INTERNAL_ERROR, "result was empty");
        }
        return res.getResult();
    }

    private <T> List<T> require(CollectionResult<T> res) {
        if (res == null) {
            throw new DomainErrorException(de.thws.application.domain.result.ErrorCode.PERSISTENCE_ERROR,
                    "result must not be null");
        }
        if (res.hasError()) {
            throw new DomainErrorException(res.getErrorCode(), res.getErrorMessage());
        }
        return res.getItems();
    }

    private void require(NoContentResult res) {
        if (res == null) {
            throw new DomainErrorException(de.thws.application.domain.result.ErrorCode.PERSISTENCE_ERROR,
                    "result must not be null");
        }
        if (res.hasError()) {
            throw new DomainErrorException(res.getErrorCode(), res.getErrorMessage());
        }
    }

}
