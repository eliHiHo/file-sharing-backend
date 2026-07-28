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
class FileFlowIT {

    private static String basic(String user, String pass) {
        String raw = user + ":" + pass;
        String b64 = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        return "Basic " + b64;
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void upload_thenGetMetadata_thenDownload_incrementsViewCount_andReturnsSameBytes() {
        String username = "ff_" + System.currentTimeMillis();
        String password = "pw";

        // 1) Register user
        given()
                .header(Constants.AUTHORIZATION_HEADER, basic(username, password))
                .when()
                .post("/users")
                .then()
                .statusCode(201);

        // 2) Create session -> get token
        var sessionResp =
                given()
                        .header(Constants.AUTHORIZATION_HEADER, basic(username, password))
                        .when()
                        .post("/sessions")
                        .then()
                        .statusCode(200)
                        .extract()
                        .response();

        String token = sessionResp.jsonPath().getString("token");
        org.junit.jupiter.api.Assertions.assertNotNull(token);
        org.junit.jupiter.api.Assertions.assertFalse(token.isBlank());

        // 3) Upload file (binary)
        byte[] payload = "hello-file-flow".getBytes(StandardCharsets.UTF_8);
        String expiresAt = Instant.now().plusSeconds(3600).toString();

        var uploadResp =
                given()
                        .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                        .header(Constants.FILENAME_HEADER, "a.txt")
                        .header(Constants.PURPOSE_HEADER, "test-purpose")
                        .header(Constants.EXPIRES_AT_HEADER, expiresAt)
                        .header(Constants.VIEW_LIMIT_HEADER, "10")
                        .header(Constants.SIZE_HEADER, String.valueOf(payload.length))
                        .contentType("application/octet-stream")
                        .body(payload)
                        .when()
                        .post("/files")
                        .then()
                        .statusCode(201)
                        .header("Location", allOf(notNullValue(), containsString("/files/")))
                        .body("id", not(isEmptyOrNullString()))
                        .body("filename", equalTo("a.txt"))
                        .body("viewLimit", equalTo(10))
                        .body("viewCount", equalTo(0))
                        .extract()
                        .response();

        String uploadId = uploadResp.jsonPath().getString("id");

        // 4) Get metadata -> should have ETag and viewCount=0
        var metaResp1 =
                given()
                        .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                        .when()
                        .get("/files/" + uploadId)
                        .then()
                        .statusCode(200)
                        .header("ETag", notNullValue())
                        .body("id", equalTo(uploadId))
                        .body("viewCount", equalTo(0))
                        .extract()
                        .response();

        String etag1 = metaResp1.getHeader("ETag");

        // 5) Download -> bytes must match (ONLY ONCE)
        byte[] downloaded =
                given()
                        .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                        .when()
                        .post("/files/" + uploadId + "/download")
                        .then()
                        .statusCode(200)
                        .header("Content-Disposition", containsString("attachment"))
                        .extract()
                        .asByteArray();

        org.junit.jupiter.api.Assertions.assertArrayEquals(payload, downloaded);

        // 6) Metadata again -> viewCount should be 1 (download increments)
        given()
                .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                .when()
                .get("/files/" + uploadId)
                .then()
                .statusCode(200)
                .body("id", equalTo(uploadId))
                .body("viewCount", equalTo(1));

        // 7) Optional caching check
        int code =
                given()
                        .header(Constants.AUTHORIZATION_HEADER, bearer(token))
                        .header("If-None-Match", etag1)
                        .when()
                        .get("/files/" + uploadId)
                        .then()
                        .extract()
                        .statusCode();

        org.junit.jupiter.api.Assertions.assertTrue(code == 200 || code == 304);
    }
}
