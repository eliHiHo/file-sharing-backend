package de.thws.adapters.in.api.rest;

import de.thws.adapters.in.api.dto.DispatcherDTO;
import de.thws.adapters.in.api.dto.Link;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

@Path("/")
@Produces(MediaType.APPLICATION_JSON)
public class Dispatcher {

    @GET
    public Response getDispatcher(@Context UriInfo uriInfo) {
        DispatcherDTO dto = new DispatcherDTO();

        String usersHref = uriInfo.getBaseUriBuilder().path("users").build().toString();
        String sessionsHref = uriInfo.getBaseUriBuilder().path("sessions").build().toString();

        dto.links.add(new Link(Constants.REL_POST_USERS, usersHref));      // register
        dto.links.add(new Link(Constants.REL_POST_SESSIONS, sessionsHref)); // login

        return Response.ok(dto).build();
    }
}
