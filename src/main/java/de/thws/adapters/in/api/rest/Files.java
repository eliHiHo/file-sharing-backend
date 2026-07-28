package de.thws.adapters.in.api.rest;

import de.thws.adapters.in.api.adapter.ApplicationServiceAdapter;
import de.thws.adapters.in.api.dto.Link;
import de.thws.adapters.in.api.dto.UploadDTO;
import de.thws.adapters.in.api.dto.UploadPatchDTO;
import de.thws.adapters.in.api.exception.DomainErrorException;
import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.models.UploadId;
import de.thws.application.domain.result.ErrorCode;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.CacheControl;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.EntityTag;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Request;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;

@Path("/files")
public class Files {

    @Inject
    ApplicationServiceAdapter adapter;

    // Upload  ->  Authorization: Bearer <token>
    @POST
    @Consumes(MediaType.APPLICATION_OCTET_STREAM)
    @Produces(MediaType.APPLICATION_JSON)
    public Response upload(
            @HeaderParam("Authorization") String authorization,
            @HeaderParam(Constants.FILENAME_HEADER) String filename,
            @HeaderParam(Constants.PURPOSE_HEADER) String purpose,
            @HeaderParam(Constants.EXPIRES_AT_HEADER) String expiresAt,
            @HeaderParam(Constants.VIEW_LIMIT_HEADER) String viewLimit,
            @HeaderParam(Constants.SIZE_HEADER) String sizeBytes,
            InputStream body,
            @Context UriInfo uriInfo
    ) {
        if (filename == null || filename.isBlank()) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, "filename header must not be blank");
        }

        SessionToken st = parseTokenFromBearer(authorization);
        Instant exp = parseInstant(expiresAt, "expiresAt header is invalid");
        int limit = parseInt(viewLimit, "viewLimit header is invalid");
        long size = parseLong(sizeBytes, "sizeBytes header is invalid");

        UploadDTO dto = adapter.uploadFile(st, filename, body, size, purpose, exp, limit);
        addUploadLinks(dto, uriInfo);

        String location = uriInfo.getBaseUriBuilder()
                .path("files")
                .path(dto.id)
                .build()
                .toString();

        return Response.created(java.net.URI.create(location))
                .entity(dto)
                .build();

    }

    // Download  ->  Authorization: Bearer <token>
    @POST
    @Path("/{id}/download")
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    public Response download(
            @HeaderParam("Authorization") String authorization,
            @PathParam("id") String id
    ) {
        SessionToken st = parseTokenFromBearer(authorization);
        UploadId uploadId = parseUploadId(id);

        UploadDTO meta = adapter.getFileMetadata(st, uploadId);
        InputStream stream = adapter.downloadFile(st, uploadId);

        String cd = contentDisposition(meta.filename);
        return Response.ok(stream)
                .header("Content-Disposition", cd)
                .build();
    }

    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    public Response getMetadata(
            @HeaderParam("Authorization") String authorization,
            @PathParam("id") String id,
            @Context UriInfo uriInfo,
            @Context Request request
    ) {
        SessionToken st = parseTokenFromBearer(authorization);
        UploadId uploadId = parseUploadId(id);

        UploadDTO dto = adapter.getFileMetadata(st, uploadId);
        addUploadLinks(dto, uriInfo);

        EntityTag etag = new EntityTag(computeUploadEtag(dto));

        CacheControl cc = new CacheControl();
        cc.setPrivate(true);
        cc.setMustRevalidate(true);
        cc.setMaxAge(0);

        Response.ResponseBuilder pre = request.evaluatePreconditions(etag);
        if (pre != null) {
            return pre
                    .cacheControl(cc)
                    .tag(etag)
                    .header("Vary", "Authorization")
                    .build();
        }

        return Response.ok(dto)
                .cacheControl(cc)
                .tag(etag)
                .header("Vary", "Authorization")
                .build();
    }

    // Delete  ->  Authorization: Bearer <token>
    @DELETE
    @Path("/{id}")
    public Response delete(
            @HeaderParam("Authorization") String authorization,
            @PathParam("id") String id
    ) {
        SessionToken st = parseTokenFromBearer(authorization);
        UploadId uploadId = parseUploadId(id);

        adapter.deleteFile(st, uploadId);
        return Response.noContent().build();
    }

    @PATCH
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public UploadDTO patchFile(
            @HeaderParam("Authorization") String authorization,
            @PathParam("id") String id,
            UploadPatchDTO body,
            @Context UriInfo uriInfo
    ) {
        SessionToken st = parseTokenFromBearer(authorization);
        UploadId uploadId = parseUploadId(id);

        UploadDTO dto = adapter.patchFile(st, uploadId, body);
        addUploadLinks(dto, uriInfo);
        return dto;
    }

    // ===== helpers =====

    private SessionToken parseTokenFromBearer(String authorization) {
        String token = AuthParser.requireBearerToken(authorization);
        try {
            return new SessionToken(token);
        } catch (RuntimeException ex) {
            throw new DomainErrorException(
                    ErrorCode.INVALID_SESSION_TOKEN,
                    "bearer token is invalid",
                    ex
            );
        }
    }

    private UploadId parseUploadId(String id) {
        if (id == null || id.isBlank()) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, "uploadId must not be blank");
        }
        try {
            return new UploadId(UUID.fromString(id));
        } catch (IllegalArgumentException ex) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, "uploadId is not a valid UUID", ex);
        }
    }

    private Instant parseInstant(String raw, String msg) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(raw);
        } catch (RuntimeException ex) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, msg, ex);
        }
    }

    private int parseInt(String raw, String msg) {
        if (raw == null || raw.isBlank()) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, msg);
        }
        try {
            return Integer.parseInt(raw);
        } catch (RuntimeException ex) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, msg, ex);
        }
    }

    private long parseLong(String raw, String msg) {
        if (raw == null || raw.isBlank()) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, msg);
        }
        try {
            return Long.parseLong(raw);
        } catch (RuntimeException ex) {
            throw new DomainErrorException(ErrorCode.BAD_REQUEST, msg, ex);
        }
    }

    private void addUploadLinks(UploadDTO dto, UriInfo uriInfo) {
        if (dto.links == null) dto.links = new ArrayList<>();

        String entryHref = uriInfo.getBaseUriBuilder()
                .path("files")
                .path(dto.id)
                .build()
                .toString();

        dto.links.add(new Link(Constants.REL_SELF, entryHref));
        dto.links.add(new Link(Constants.REL_DOWNLOAD, entryHref + "/download"));
        dto.links.add(new Link(Constants.REL_DELETE, entryHref));
        dto.links.add(new Link(Constants.REL_PATCH, entryHref));
    }

    private static String computeUploadEtag(UploadDTO dto) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");

            if (dto == null) {
                md.update("null".getBytes(StandardCharsets.UTF_8));
            } else {
                String s = (dto.id + "|" + dto.filename + "|" + dto.purpose + "|" + dto.expiresAt + "|" + dto.viewLimit + "|" + dto.viewCount);
                md.update(s.getBytes(StandardCharsets.UTF_8));
            }

            byte[] hash = md.digest();
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "weak";
        }
    }

    private static String contentDisposition(String filename) {
        if (filename == null || filename.isBlank()) {
            filename = "download";
        }

        String safe = filename
                .replace("\"", "")
                .replace("\r", "")
                .replace("\n", "");

        String encoded = java.net.URLEncoder
                .encode(filename, StandardCharsets.UTF_8)
                .replace("+", "%20");

        return "attachment; filename=\"" + safe + "\"; filename*=UTF-8''" + encoded;
    }


}
