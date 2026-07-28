package de.thws.adapters.in.api.mapper;

import de.thws.adapters.in.api.dto.*;
import de.thws.application.domain.models.Session;
import de.thws.application.domain.models.Upload;
import de.thws.application.domain.models.User;

import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@ApplicationScoped
public class ApiMapper {

    // User
    public UserDTO toUserDTO(User user) {
        Objects.requireNonNull(user, "user must not be null");

        UserDTO dto = new UserDTO();
        dto.id = user.getId().value().toString();
        dto.createdAt = iso(user.getCreatedAt());
        return dto;
    }

    // Session
    public SessionDTO toSessionDTO(Session session) {
        Objects.requireNonNull(session, "session must not be null");

        SessionDTO dto = new SessionDTO();
        dto.id = session.getId().value().toString();
        dto.token = session.getToken().asString();       // <- neu (oder .getToken().value)
        dto.createdAt = iso(session.getCreatedAt());
        dto.expiresAt = iso(session.getExpiresAt());
        return dto;
    }


    // Upload
    public UploadDTO toUploadDTO(Upload upload) {
        Objects.requireNonNull(upload, "upload must not be null");

        UploadDTO dto = new UploadDTO();
        dto.id = upload.getId().value().toString();

        dto.filename = upload.getFilename();
        dto.purpose = upload.getPurpose();

        dto.createdAt = iso(upload.getCreatedAt());
        dto.expiresAt = iso(upload.getExpiresAt());

        dto.viewLimit = upload.getViewLimit();
        dto.viewCount = upload.getViewCount();

        return dto;
    }

    // Inbox
    public InboxItemDTO toInboxItemDTO(Upload upload) {
        Objects.requireNonNull(upload, "upload must not be null");

        InboxItemDTO dto = new InboxItemDTO();
        dto.id = upload.getId().value().toString();
        dto.filename = upload.getFilename();
        dto.purpose = upload.getPurpose();

        dto.createdAt = iso(upload.getCreatedAt());
        dto.expiresAt = iso(upload.getExpiresAt());

        dto.viewLimit = upload.getViewLimit();
        dto.viewCount = upload.getViewCount();

        return dto;
    }

    public InboxResponseDTO toInboxResponseDTO(List<Upload> uploads) {
        InboxResponseDTO dto = new InboxResponseDTO();
        if (uploads == null || uploads.isEmpty()) {
            return dto; // dto.items ist default = new ArrayList<>()
        }

        dto.items = uploads.stream()
                .map(this::toInboxItemDTO)
                .toList();

        return dto;
    }

    // Helper
    private static String iso(Instant instant) {
        return instant == null ? null : instant.toString();
    }

    private static String safeToString(Object valueObject) {
        return valueObject == null ? null : valueObject.toString();
    }
}
