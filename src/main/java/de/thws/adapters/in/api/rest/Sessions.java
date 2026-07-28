package de.thws.adapters.in.api.rest;

import de.thws.adapters.in.api.adapter.ApplicationServiceAdapter;
import de.thws.adapters.in.api.dto.Link;
import de.thws.adapters.in.api.dto.SessionDTO;
import de.thws.adapters.in.api.exception.DomainErrorException;
import de.thws.application.domain.models.SessionToken;
import de.thws.application.domain.result.ErrorCode;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.UriInfo;

import java.util.ArrayList;

@Path("/sessions")
@Produces(MediaType.APPLICATION_JSON)
public class Sessions {

    @Inject
    ApplicationServiceAdapter adapter;

    // Login / create session  ->  Authorization: Basic <base64(user:pass)>
    @POST
    public SessionDTO createSession(
            @HeaderParam("Authorization") String authorization,
            @Context UriInfo uriInfo
    ) {
        AuthParser.Credentials creds = AuthParser.requireBasic(authorization);
        SessionDTO dto = adapter.createSession(creds.user(), creds.pass());

        if (dto.links == null) dto.links = new ArrayList<>();

        String sessionsHref = uriInfo.getBaseUriBuilder().path("sessions").build().toString();
        String inboxHref = uriInfo.getBaseUriBuilder().path("inbox").build().toString();
        String filesHref = uriInfo.getBaseUriBuilder().path("files").build().toString();

        dto.links.add(new Link(Constants.REL_SELF, sessionsHref));
        dto.links.add(new Link(Constants.REL_SESSIONS, sessionsHref));
        dto.links.add(new Link(Constants.REL_INBOX, inboxHref));
        dto.links.add(new Link(Constants.REL_FILES, filesHref));

        return dto;
    }

    // Optional: check session token  ->  Authorization: Bearer <token>
    @GET
    public SessionDTO getSession(
            @HeaderParam("Authorization") String authorization,
            @Context UriInfo uriInfo
    ) {
        String rawToken = AuthParser.requireBearerToken(authorization);
        SessionDTO dto = adapter.getSession(parseToken(rawToken));

        if (dto.links == null) dto.links = new ArrayList<>();

        String sessionsHref = uriInfo.getBaseUriBuilder().path("sessions").build().toString();
        String inboxHref = uriInfo.getBaseUriBuilder().path("inbox").build().toString();
        String filesHref = uriInfo.getBaseUriBuilder().path("files").build().toString();

        dto.links.add(new Link(Constants.REL_SELF, sessionsHref));
        dto.links.add(new Link(Constants.REL_SESSIONS, sessionsHref));
        dto.links.add(new Link(Constants.REL_INBOX, inboxHref));
        dto.links.add(new Link(Constants.REL_FILES, filesHref));

        return dto;
    }

    private SessionToken parseToken(String token) {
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
}
