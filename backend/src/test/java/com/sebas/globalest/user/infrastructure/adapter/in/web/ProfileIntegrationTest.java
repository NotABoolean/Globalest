package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * El perfil de principio a fin, con PostgreSQL, Redis y el disco de verdad.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProfileIntegrationTest {

    @TempDir
    static Path uploads;

    @DynamicPropertySource
    static void useTemporaryUploads(DynamicPropertyRegistry registry) {
        registry.add("globalest.media.upload-dir", () -> uploads.toAbsolutePath().toString());
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    @DisplayName("Cambiar los datos se guarda, y un nombre de usuario ajeno devuelve 409")
    void shouldUpdateProfileAndRejectTakenUsername() throws Exception {
        register("perfil_uno");
        register("perfil_dos");
        String token = login("perfil_uno", "gato-negro-2026!").get("accessToken").asString();

        HttpResponse<String> changed = json("PUT", "/api/v1/users/me", profile("perfil_nuevo", "perfil_uno"), token);
        assertThat(changed.statusCode()).isEqualTo(200);
        JsonNode me = read(json("GET", "/api/v1/users/me", null, token));
        assertThat(me.get("username").asString()).isEqualTo("perfil_nuevo");
        assertThat(me.get("firstName").asString()).isEqualTo("Ana");

        // Una segunda edición seguida también funciona: la versión de la fila avanza.
        assertThat(json("PUT", "/api/v1/users/me", profile("perfil_uno", "perfil_uno"), token).statusCode()).isEqualTo(200);

        HttpResponse<String> taken = json("PUT", "/api/v1/users/me", profile("perfil_dos", "perfil_uno"), token);
        assertThat(taken.statusCode()).isEqualTo(409);
        assertThat(taken.body()).contains("DUPLICATE_USERNAME");
    }

    @Test
    @DisplayName("Al cambiar la contraseña se cierran todas las sesiones y solo vale la nueva")
    void shouldCloseEverySessionAfterChangingPassword() throws Exception {
        register("clave_nueva");
        JsonNode phone = login("clave_nueva", "gato-negro-2026!");
        JsonNode laptop = login("clave_nueva", "gato-negro-2026!");

        HttpResponse<String> changed = json("PUT", "/api/v1/users/me/password", """
                {"currentPassword": "gato-negro-2026!", "newPassword": "una frase bien larga"}
                """, phone.get("accessToken").asString());
        assertThat(changed.statusCode()).isEqualTo(204);

        for (JsonNode session : new JsonNode[]{phone, laptop}) {
            HttpResponse<String> refresh = json("POST", "/api/v1/auth/refresh",
                    "{\"refreshToken\":\"" + session.get("refreshToken").asString() + "\"}", null);
            assertThat(refresh.statusCode()).isEqualTo(401);
        }
        assertThat(json("POST", "/api/v1/auth/login", credentials("clave_nueva", "gato-negro-2026!"), null).statusCode())
                .isEqualTo(401);
        JsonNode fresh = login("clave_nueva", "una frase bien larga");
        assertThat(json("POST", "/api/v1/auth/refresh",
                "{\"refreshToken\":\"" + fresh.get("refreshToken").asString() + "\"}", null).statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("La foto se sube, se ve sin sesión y, al quitarla, deja de existir")
    void shouldUploadServeAndDeleteThePhoto() throws Exception {
        register("con_foto");
        String token = login("con_foto", "gato-negro-2026!").get("accessToken").asString();

        String first = read(upload(token)).get("photo").asString();
        assertThat(status("/api/v1/media/tours/" + first + "?size=mini")).isEqualTo(200);

        String second = read(upload(token)).get("photo").asString();
        assertThat(second).isNotEqualTo(first);
        assertThat(status("/api/v1/media/tours/" + first)).isEqualTo(404);

        JsonNode me = read(json("DELETE", "/api/v1/users/me/photo", null, token));
        assertThat(me.get("photo").isNull()).isTrue();
        assertThat(status("/api/v1/media/tours/" + second)).isEqualTo(404);
        try (var files = Files.list(uploads)) {
            assertThat(files).isEmpty();
        }
    }

    private HttpResponse<String> upload(String token) throws Exception {
        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB), "png", png);
        var body = new ByteArrayOutputStream();
        body.write("--limite\r\nContent-Disposition: form-data; name=\"file\"; filename=\"yo.png\"\r\nContent-Type: image/png\r\n\r\n"
                .getBytes(StandardCharsets.UTF_8));
        body.write(png.toByteArray());
        body.write("\r\n--limite--\r\n".getBytes(StandardCharsets.UTF_8));
        return http.send(HttpRequest.newBuilder(uri("/api/v1/users/me/photo"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "multipart/form-data; boundary=limite")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private void register(String username) throws Exception {
        assertThat(json("POST", "/api/v1/users/register", """
                {
                  "username": "%1$s", "firstName": "Test", "lastName": "User",
                  "email": "%1$s@globalest.com", "password": "gato-negro-2026!", "role": "TRAVELER"
                }
                """.formatted(username), null).statusCode()).isEqualTo(201);
    }

    private JsonNode login(String username, String password) throws Exception {
        HttpResponse<String> response = json("POST", "/api/v1/auth/login", credentials(username, password), null);
        assertThat(response.statusCode()).isEqualTo(200);
        return read(response);
    }

    private static String credentials(String username, String password) {
        return "{\"identifier\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private static String profile(String username, String emailName) {
        return """
                {"username": "%s", "firstName": "Ana", "lastName": "Ruiz", "email": "%s@globalest.com"}
                """.formatted(username, emailName);
    }

    private HttpResponse<String> json(String method, String path, String body, String token) throws Exception {
        var request = HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        request.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private int status(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path)).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private JsonNode read(HttpResponse<String> response) throws Exception {
        return jsonMapper.readTree(response.body());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
