package de.thws.adapters.in.api;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class AuthErrorIT {

    private static String basic(String user, String pass) {
        String raw = user + ":" + pass;
        String b64 = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        return "Basic " + b64;
    }

    @Test
    void registerUser_missingAuthorization_returns401() {
        given()
                .when()
                .post("/users")
                .then()
                .statusCode(401)
                .body("error", equalTo("UNAUTHORIZED"))
                .body("message", containsString("Authorization must be 'Basic"));
    }

    @Test
    void registerUser_invalidBase64_returns400() {
        given()
                .header("Authorization", "Basic !!!not-base64!!!")
                .when()
                .post("/users")
                .then()
                .statusCode(400)
                .body("error", equalTo("BAD_REQUEST"))
                .body("message", containsString("Invalid Basic credentials encoding"));
    }

    @Test
    void registerUser_missingColon_returns400() {
        String b64 = Base64.getEncoder().encodeToString("alice-only".getBytes(StandardCharsets.UTF_8));

        given()
                .header("Authorization", "Basic " + b64)
                .when()
                .post("/users")
                .then()
                .statusCode(400)
                .body("error", equalTo("BAD_REQUEST"))
                .body("message", containsString("Basic credentials must be 'user:pass'"));
    }

    @Test
    void getSession_missingBearer_returns401() {
        given()
                .when()
                .get("/sessions")
                .then()
                .statusCode(401)
                .body("error", equalTo("UNAUTHORIZED"))
                .body("message", containsString("Authorization must be 'Bearer"));
    }

    @Test
    void getSession_blankBearer_returns401() {
        given()
                .header("Authorization", "Bearer   ")
                .when()
                .get("/sessions")
                .then()
                .statusCode(401)
                .body("error", equalTo("INVALID_SESSION_TOKEN"))
                .body("message", containsString("must not be blank"));
    }

    @Test
    void inbox_missingBearer_returns401_invalidSessionToken_dueToCatching() {
        // Hinweis: Inbox.catch(RuntimeException) fängt auch DomainErrorException(UNAUTHORIZED)
        // und mapped dann zu INVALID_SESSION_TOKEN. Testt den Ist-Zustand.
        given()
                .when()
                .get("/inbox?offset=0&size=20")
                .then()
                .statusCode(401)
                .body("error", equalTo("INVALID_SESSION_TOKEN"))
                .body("message", containsString("bearer token is invalid"));
    }

    @Test
    void filesUpload_missingBearer_returns401() {
        // filename muss gesetzt sein, sonst kommt vorher BAD_REQUEST und wir testen nicht Auth
        given()
                .header("X-Filename", "a.txt")
                .header("X-View-Limit", "1")
                .header("X-Size-Bytes", "0")
                .contentType("application/octet-stream")
                .body(new byte[0])
                .when()
                .post("/files")
                .then()
                .statusCode(401)
                .body("error", equalTo("UNAUTHORIZED"))
                .body("message", containsString("Authorization must be 'Bearer"));
    }
}
