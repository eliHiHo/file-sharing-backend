package de.thws.adapters.in.api;

import de.thws.adapters.in.api.rest.Constants;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class UserSessionFlowIT {

    private static String basic(String user, String pass) {
        String raw = user + ":" + pass;
        String b64 = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        return "Basic " + b64;
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void register_thenCreateSession_thenGetSession_happyPath() {
        String username = "us_" + System.currentTimeMillis();
        String password = "pw";

        // 1) Register user
        given()
                .header(Constants.AUTHORIZATION_HEADER, basic(username, password))
                .when()
                .post("/users")
                .then()
                .statusCode(201)
                .body("id", not(isEmptyOrNullString()))
                .body("createdAt", not(isEmptyOrNullString()))
                .body("links.find { it.rel == '" + Constants.REL_POST_SESSIONS + "' }.href",
                        allOf(notNullValue(), containsString("/sessions")));

        // 2) Create session (login)
        var sessionResp =
                given()
                        .header(Constants.AUTHORIZATION_HEADER, basic(username, password))
                        .when()
                        .post("/sessions")
                        .then()
                        .statusCode(200)
                        .body("id", not(isEmptyOrNullString()))
                        .body("token", not(isEmptyOrNullString()))
                        .body("createdAt", not(isEmptyOrNullString()))
                        .body("expiresAt", not(isEmptyOrNullString()))
                        .body("links.find { it.rel == '" + Constants.REL_INBOX + "' }.href",
                                allOf(notNullValue(), containsString("/inbox")))
                        .body("links.find { it.rel == '" + Constants.REL_FILES + "' }.href",
                                allOf(notNullValue(), containsString("/files")))
                        .extract()
                        .response();

        String token = sessionResp.jsonPath().getString("token");
        assertNotNull(token);
        assertFalse(token.isBlank());

        // 3) Get session with Bearer token
        given()
                .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                .when()
                .get("/sessions")
                .then()
                .statusCode(200)
                .body("token", equalTo(token))
                .body("links.find { it.rel == '" + Constants.REL_INBOX + "' }.href",
                        allOf(notNullValue(), containsString("/inbox")))
                .body("links.find { it.rel == '" + Constants.REL_FILES + "' }.href",
                        allOf(notNullValue(), containsString("/files")));
    }

    @Test
    void register_sameUsernameTwice_returns409() {
        String username = "dup_" + System.currentTimeMillis();
        String password = "pw";

        // first register ok
        given()
                .header(Constants.AUTHORIZATION_HEADER, basic(username, password))
                .when()
                .post("/users")
                .then()
                .statusCode(201);

        // second register -> conflict
        given()
                .header(Constants.AUTHORIZATION_HEADER, basic(username, password))
                .when()
                .post("/users")
                .then()
                .statusCode(409)
                .body("error", equalTo("USERNAME_ALREADY_EXISTS"))
                .body("message", not(isEmptyOrNullString()));
    }

    @Test
    void createSession_wrongPassword_returns401() {
        String username = "wp_" + System.currentTimeMillis();
        String password = "pw";

        // register user
        given()
                .header(Constants.AUTHORIZATION_HEADER, basic(username, password))
                .when()
                .post("/users")
                .then()
                .statusCode(201);

        // login with wrong password
        given()
                .header(Constants.AUTHORIZATION_HEADER, basic(username, "wrong"))
                .when()
                .post("/sessions")
                .then()
                .statusCode(401)
                .body("error", not(isEmptyOrNullString()))
                .body("message", not(isEmptyOrNullString()));
    }
}
