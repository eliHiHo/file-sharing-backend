package de.thws.adapters.in.api;

import de.thws.adapters.in.api.rest.Constants;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class InboxFlowIT {

    private static String basic(String user, String pass) {
        String raw = user + ":" + pass;
        String b64 = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        return "Basic " + b64;
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String registerUser(String username, String password) {
        given()
                .header(Constants.AUTHORIZATION_HEADER, basic(username, password))
                .when()
                .post("/users")
                .then()
                .statusCode(201);

        return username;
    }

    private static String createSessionToken(String username, String password) {
        var resp = given()
                .header(Constants.AUTHORIZATION_HEADER, basic(username, password))
                .when()
                .post("/sessions")
                .then()
                .statusCode(200)
                .body("token", not(isEmptyOrNullString()))
                .extract()
                .response();

        return resp.jsonPath().getString("token");
    }

    private static String upload(String token, String filename) {
        byte[] payload = ("payload-" + filename).getBytes(StandardCharsets.UTF_8);
        String expiresAt = Instant.now().plusSeconds(3600).toString();

        var resp = given()
                .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                .header(Constants.FILENAME_HEADER, filename)
                .header(Constants.PURPOSE_HEADER, "inbox-test")
                .header(Constants.EXPIRES_AT_HEADER, expiresAt)
                .header(Constants.VIEW_LIMIT_HEADER, "10")
                .header(Constants.SIZE_HEADER, String.valueOf(payload.length))
                .contentType("application/octet-stream")
                .body(payload)
                .when()
                .post("/files")
                .then()
                .statusCode(201)
                .body("id", not(isEmptyOrNullString()))
                .body("filename", equalTo(filename))
                .extract()
                .response();

        return resp.jsonPath().getString("id");
    }

    @Test
    void inbox_paging_and_search_work_and_etag_returns304() throws Exception {
        String username = "inbox_" + System.currentTimeMillis();
        String password = "pw";

        registerUser(username, password);
        String token = createSessionToken(username, password);

        // 3 uploads, so we can test paging (size=2)
        upload(token, "alpha.txt");
        Thread.sleep(5);
        upload(token, "bravo.txt");
        Thread.sleep(5);
        upload(token, "charlie.log");

        // Page 1: offset=0,size=2 -> should return 2 items and NEXT link
        var page1 = given()
                .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                .when()
                .get("/inbox?offset=0&size=2")
                .then()
                .statusCode(200)
                .body("items.size()", equalTo(2))
                .body("links.find { it.rel == 'self' }.href", containsString("/inbox"))
                .body("links.find { it.rel == 'next' }.href", containsString("offset=2"))
                .extract()
                .response();

        String etag1 = page1.getHeader("ETag");
        org.junit.jupiter.api.Assertions.assertNotNull(etag1);

        // Page 2: offset=2,size=2 -> should return 1 remaining item and PREV link, no NEXT link
        given()
                .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                .when()
                .get("/inbox?offset=2&size=2")
                .then()
                .statusCode(200)
                .body("items.size()", equalTo(1))
                .body("links.find { it.rel == 'self' }.href", containsString("offset=2"))
                .body("links.find { it.rel == 'prev' }.href", containsString("offset=0"))
                .body("links.find { it.rel == 'next' }", nullValue());

        // Search filter: should only return charlie.log
        given()
                .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                .when()
                .get("/inbox?offset=0&size=20&search=charlie")
                .then()
                .statusCode(200)
                .body("items.size()", equalTo(1))
                .body("items[0].filename", equalTo("charlie.log"));

        // Caching: same request + If-None-Match -> 304
        given()
                .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                .header("If-None-Match", etag1)
                .when()
                .get("/inbox?offset=0&size=2")
                .then()
                .statusCode(304);
    }
}
