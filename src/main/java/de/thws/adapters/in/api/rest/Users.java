package de.thws.adapters.in.api.rest;

import de.thws.adapters.in.api.adapter.ApplicationServiceAdapter;
import de.thws.adapters.in.api.dto.Link;
import de.thws.adapters.in.api.dto.UserDTO;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.util.ArrayList;

@Path("/users")
@Produces(MediaType.APPLICATION_JSON)
public class Users {

    @Inject
    ApplicationServiceAdapter adapter;

    // Register user  ->  Authorization: Basic <base64(user:pass)>
    @POST
    public Response registerUser(
            @HeaderParam("Authorization") String authorization,
            @Context UriInfo uriInfo
    ) {
        AuthParser.Credentials creds = AuthParser.requireBasic(authorization);
        UserDTO dto = adapter.registerUser(creds.user(), creds.pass());

        if (dto.links == null) dto.links = new ArrayList<>();

        String usersHref = uriInfo.getBaseUriBuilder().path("users").build().toString();
        String sessionsHref = uriInfo.getBaseUriBuilder().path("sessions").build().toString();

        dto.links.add(new Link(Constants.REL_SELF, usersHref)); // optional
        dto.links.add(new Link(Constants.REL_POST_SESSIONS, sessionsHref)); // login next

        return Response.status(Response.Status.CREATED)
                .entity(dto)
                .build();
    }
}
