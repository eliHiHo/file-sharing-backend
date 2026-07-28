package de.thws.adapters.in.api.rest;

import de.thws.adapters.in.api.adapter.ApplicationServiceAdapter;
import de.thws.adapters.in.api.dto.InboxResponseDTO;
import de.thws.adapters.in.api.dto.Link;
import de.thws.adapters.in.api.exception.DomainErrorException;
import de.thws.application.domain.models.SessionToken;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

@Path("/inbox")
@Produces(MediaType.APPLICATION_JSON)
public class Inbox {

    @Inject
    ApplicationServiceAdapter adapter;

    @GET
    public Response listInbox(
            @HeaderParam("Authorization") String authorization,
            @QueryParam("offset") @DefaultValue("0") int offset,
            @QueryParam("size") @DefaultValue("20") int size,
            @QueryParam("search") String search,
            @Context UriInfo uriInfo,
            @Context Request request
    ) {
        // validate
        if (offset < 0) throw new DomainErrorException(ErrorCode.BAD_REQUEST, "offset must be >= 0");
        if (size < 1 || size > 100) throw new DomainErrorException(ErrorCode.BAD_REQUEST, "size must be 1..100");

        SessionToken token = parseToken(authorization);

        int requestedSize = size;
        int fetchSize = size + 1;

        InboxResponseDTO dto = adapter.listInbox(token, offset, fetchSize, search);
        if (dto.items == null) dto.items = new ArrayList<>();

        boolean hasNext = dto.items.size() > requestedSize;
        if (hasNext) {
            dto.items = dto.items.subList(0, requestedSize);
        }

        List<Link> links = new ArrayList<>();
        links.add(buildInboxLink(uriInfo, Constants.REL_SELF, offset, requestedSize, search));

        if (offset > 0) {
            int prevOffset = Math.max(0, offset - requestedSize);
            links.add(buildInboxLink(uriInfo, Constants.REL_PREV, prevOffset, requestedSize, search));
        }

        if (hasNext) {
            int nextOffset = offset + requestedSize;
            links.add(buildInboxLink(uriInfo, Constants.REL_NEXT, nextOffset, requestedSize, search));
        }

        for (var item : dto.items) {
            String entryHref = uriInfo.getBaseUriBuilder()
                    .path("files")
                    .path(item.id)
                    .build()
                    .toString();

            if (item.links == null) item.links = new ArrayList<>();

            item.links.add(new Link(Constants.REL_SELF, entryHref));
            item.links.add(new Link(Constants.REL_DOWNLOAD, entryHref + "/download"));
            item.links.add(new Link(Constants.REL_DELETE, entryHref));
            item.links.add(new Link(Constants.REL_PATCH, entryHref));
        }

        dto.links = links;

        // ===== Caching (Validation Model via ETag) =====
        EntityTag etag = new EntityTag(computeInboxEtag(dto, offset, requestedSize, search));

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

    private Link buildInboxLink(UriInfo uriInfo, String rel, int offset, int size, String search) {
        var builder = uriInfo.getBaseUriBuilder()
                .path("inbox")
                .queryParam("offset", offset)
                .queryParam("size", size);

        if (search != null && !search.isBlank()) {
            builder.queryParam("search", search);
        }

        return new Link(rel, builder.build().toString());
    }

    private SessionToken parseToken(String authorizationHeader) {
        try {
            String raw = AuthParser.requireBearerToken(authorizationHeader);
            return new SessionToken(raw);
        } catch (RuntimeException ex) {
            throw new DomainErrorException(
                    ErrorCode.INVALID_SESSION_TOKEN,
                    "bearer token is invalid",
                    ex
            );
        }
    }

    private static String computeInboxEtag(InboxResponseDTO dto, int offset, int size, String search) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");

            String headerPart = "offset=" + offset + ";size=" + size + ";search=" + (search == null ? "" : search);
            md.update(headerPart.getBytes(StandardCharsets.UTF_8));

            if (dto != null && dto.items != null) {
                for (var it : dto.items) {
                    String s = it.id + "|" +
                            it.filename + "|" +
                            it.purpose + "|" +
                            it.expiresAt + "|" +
                            it.viewLimit + "|" +
                            it.viewCount;
                    md.update(s.getBytes(StandardCharsets.UTF_8));
                }
            }

            byte[] hash = md.digest();
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "weak";   // <-- WICHTIG
        }
    }
}
