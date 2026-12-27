package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthIntegrationTest {

    private static final String REFRESH_KEY_PREFIX = "globalest:auth:refresh:";

    @LocalServerPort
    private int port;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private JsonMapper jsonMapper;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    @DisplayName("Ciclo completo register -> login -> /me -> refresh -> replay 401 -> logout -> replay 401 guardando solo SHA-256 en Redis")
    void shouldCompleteFullAuthLifecycleAndStoreOnlyHashedRefreshTokenInRedis() throws Exception {
        registerUser("auth_lifecycle", "Auth.Lifecycle@GLOBALEST.com", "gato-negro-2026!");

        HttpResponse<String> loginResponse = postJson("/api/v1/auth/login", """
                {
                  "email": "AUTH.LIFECYCLE@globalest.com",
                  "password": "gato-negro-2026!"
                }
                """);
        assertThat(loginResponse.statusCode()).isEqualTo(200);

        JsonNode loginJson = jsonMapper.readTree(loginResponse.body());
        String accessToken = loginJson.get("accessToken").asString();
        String refreshToken = loginJson.get("refreshToken").asString();

        assertThat(loginJson.get("tokenType").asString()).isEqualTo("Bearer");
        assertThat(accessToken).isNotBlank();
        assertThat(refreshToken).isNotBlank();

        String hashedKey = REFRESH_KEY_PREFIX + sha256Hex(refreshToken);
        assertThat(redisTemplate.hasKey(REFRESH_KEY_PREFIX + refreshToken)).isFalse();
        assertThat(redisTemplate.hasKey(hashedKey)).isTrue();
        assertThat(redisTemplate.getExpire(hashedKey, TimeUnit.SECONDS)).isPositive();

        HttpResponse<String> meResponse = getWithBearer("/api/v1/users/me", accessToken);
        assertThat(meResponse.statusCode()).isEqualTo(200);
        assertThat(meResponse.body()).doesNotContain("password", "passwordHash");

        JsonNode meJson = jsonMapper.readTree(meResponse.body());
        assertThat(meJson.get("email").asString()).isEqualTo("auth.lifecycle@globalest.com");
        assertThat(meJson.get("username").asString()).isEqualTo("auth_lifecycle");
        assertThat(meJson.get("role").asString()).isEqualTo("TRAVELER");

        HttpResponse<String> refreshResponse = postJson("/api/v1/auth/refresh", """
                {
                  "refreshToken": "%s"
                }
                """.formatted(refreshToken));
        assertThat(refreshResponse.statusCode()).isEqualTo(200);

        JsonNode refreshedJson = jsonMapper.readTree(refreshResponse.body());
        String newRefreshToken = refreshedJson.get("refreshToken").asString();
        assertThat(refreshedJson.get("accessToken").asString()).isNotBlank();
        assertThat(newRefreshToken).isNotBlank().isNotEqualTo(refreshToken);

        HttpResponse<String> replayOldResponse = postJson("/api/v1/auth/refresh", """
                {
                  "refreshToken": "%s"
                }
                """.formatted(refreshToken));
        assertThat(replayOldResponse.statusCode()).isEqualTo(401);
        assertThat(replayOldResponse.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");
        assertThat(replayOldResponse.body()).contains("INVALID_REFRESH_TOKEN");

        HttpResponse<String> logoutResponse = postJson("/api/v1/auth/logout", """
                {
                  "refreshToken": "%s"
                }
                """.formatted(newRefreshToken));
        assertThat(logoutResponse.statusCode()).isEqualTo(204);

        HttpResponse<String> refreshAfterLogout = postJson("/api/v1/auth/refresh", """
                {
                  "refreshToken": "%s"
                }
                """.formatted(newRefreshToken));
        assertThat(refreshAfterLogout.statusCode()).isEqualTo(401);
        assertThat(refreshAfterLogout.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");
        assertThat(refreshAfterLogout.body()).contains("INVALID_REFRESH_TOKEN");
    }

    @Test
    @DisplayName("Dos peticiones simultáneas de refresh con el mismo token deben devolver exactamente un 200 y un 401, y la sesión ganadora sigue viva")
    void shouldPreventConcurrentRefreshTokenReplay() throws Exception {
        registerUser("auth_concurrent", "auth.concurrent@globalest.com", "gato-negro-2026!");

        HttpResponse<String> loginResponse = postJson("/api/v1/auth/login", """
                {
                  "email": "auth.concurrent@globalest.com",
                  "password": "gato-negro-2026!"
                }
                """);
        assertThat(loginResponse.statusCode()).isEqualTo(200);
        String refreshToken = jsonMapper.readTree(loginResponse.body()).get("refreshToken").asString();

        String refreshPayload = """
                {
                  "refreshToken": "%s"
                }
                """.formatted(refreshToken);

        var barrier = new CyclicBarrier(2);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var req1 = CompletableFuture.supplyAsync(() -> postAtBarrier("/api/v1/auth/refresh", refreshPayload, barrier), executor);
            var req2 = CompletableFuture.supplyAsync(() -> postAtBarrier("/api/v1/auth/refresh", refreshPayload, barrier), executor);

            List<HttpResponse<String>> responses = List.of(req1.join(), req2.join());

            assertThat(responses).extracting(HttpResponse::statusCode)
                    .containsExactlyInAnyOrder(200, 401);

            HttpResponse<String> rejected = responses.stream()
                    .filter(r -> r.statusCode() == 401)
                    .findFirst()
                    .orElseThrow();
            assertThat(rejected.headers().firstValue("Content-Type").orElse(""))
                    .contains("application/problem+json");
            assertThat(rejected.body()).contains("INVALID_REFRESH_TOKEN");

            HttpResponse<String> accepted = responses.stream()
                    .filter(r -> r.statusCode() == 200)
                    .findFirst()
                    .orElseThrow();
            String winnerToken = jsonMapper.readTree(accepted.body()).get("refreshToken").asString();
            assertThat(refresh(winnerToken).statusCode()).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("Repetir un token gastado cuando ya ha pasado el margen cierra la sesión entera")
    void shouldRevokeFamilyWhenTokenIsReusedAfterGracePeriod() throws Exception {
        registerUser("auth_reuse", "auth.reuse@globalest.com", "gato-negro-2026!");
        HttpResponse<String> loginResponse = postJson("/api/v1/auth/login", """
                {
                  "email": "auth.reuse@globalest.com",
                  "password": "gato-negro-2026!"
                }
                """);
        String oldToken = jsonMapper.readTree(loginResponse.body()).get("refreshToken").asString();
        HttpResponse<String> rotated = refresh(oldToken);
        assertThat(rotated.statusCode()).isEqualTo(200);
        String newToken = jsonMapper.readTree(rotated.body()).get("refreshToken").asString();

        // El margen es una clave que caduca sola a los 10 segundos: borrarla equivale a esperar.
        String graceKey = REFRESH_KEY_PREFIX + "grace:" + sha256Hex(oldToken);
        assertThat(redisTemplate.getExpire(graceKey, TimeUnit.MILLISECONDS)).isBetween(1L, 10_000L);
        redisTemplate.delete(graceKey);

        assertThat(refresh(oldToken).statusCode()).isEqualTo(401);
        assertThat(refresh(newToken).statusCode()).isEqualTo(401);
    }

    @Test
    @DisplayName("Contraseña incorrecta y email inexistente deben devolver 401 INVALID_CREDENTIALS con idéntico detail anti-enumeración")
    void shouldReturnIdentical401ProblemDetailForWrongPasswordAndUnknownEmail() throws Exception {
        registerUser("auth_antienum", "auth.antienum@globalest.com", "gato-negro-2026!");

        HttpResponse<String> wrongPasswordResponse = postJson("/api/v1/auth/login", """
                {
                  "email": "auth.antienum@globalest.com",
                  "password": "WrongPassword2026!"
                }
                """);
        HttpResponse<String> unknownEmailResponse = postJson("/api/v1/auth/login", """
                {
                  "email": "unknown.user@globalest.com",
                  "password": "WrongPassword2026!"
                }
                """);

        assertThat(wrongPasswordResponse.statusCode()).isEqualTo(401);
        assertThat(unknownEmailResponse.statusCode()).isEqualTo(401);
        assertThat(wrongPasswordResponse.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");
        assertThat(unknownEmailResponse.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");

        JsonNode wrongJson = jsonMapper.readTree(wrongPasswordResponse.body());
        JsonNode unknownJson = jsonMapper.readTree(unknownEmailResponse.body());
        assertThat(wrongJson.get("errorCode").asString()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(unknownJson.get("errorCode").asString()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(wrongJson.get("detail").asString()).isEqualTo(unknownJson.get("detail").asString());
    }

    @Test
    @DisplayName("POST /api/v1/auth/login debe permitir iniciar sesión con username sin importar mayúsculas")
    void shouldLoginWithUsernameIgnoreCaseAgainstPostgres() throws Exception {
        registerUser("Auth_Username_Login", "auth.username@globalest.com", "gato-negro-2026!");

        HttpResponse<String> loginResponse = postJson("/api/v1/auth/login", """
                {
                  "identifier": "auth_username_login",
                  "password": "gato-negro-2026!"
                }
                """);
        assertThat(loginResponse.statusCode()).isEqualTo(200);
        String accessToken = jsonMapper.readTree(loginResponse.body()).get("accessToken").asString();

        HttpResponse<String> meResponse = getWithBearer("/api/v1/users/me", accessToken);
        assertThat(meResponse.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(meResponse.body()).get("username").asString())
                .isEqualTo("Auth_Username_Login");
    }

    @Test
    @DisplayName("GET /api/v1/users/me sin token o con token falsificado debe devolver 401 UNAUTHORIZED")
    void shouldRejectMissingOrForgedBearerTokenOnProtectedProfileEndpoint() throws Exception {
        HttpRequest noHeaderRequest = HttpRequest.newBuilder(uri("/api/v1/users/me"))
                .GET()
                .build();
        HttpResponse<String> noHeaderResponse = httpClient.send(noHeaderRequest, HttpResponse.BodyHandlers.ofString());

        assertThat(noHeaderResponse.statusCode()).isEqualTo(401);
        assertThat(noHeaderResponse.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");
        assertThat(noHeaderResponse.body()).contains("UNAUTHORIZED");

        HttpResponse<String> forgedResponse = getWithBearer("/api/v1/users/me", "forged.token.value");
        assertThat(forgedResponse.statusCode()).isEqualTo(401);
        assertThat(forgedResponse.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");
        assertThat(forgedResponse.body()).contains("UNAUTHORIZED");
    }

    private void registerUser(String username, String email, String password) throws Exception {
        HttpResponse<String> response = postJson("/api/v1/users/register", """
                {
                  "username": "%s",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "secondLastName": "García",
                  "email": "%s",
                  "password": "%s",
                  "role": "TRAVELER"
                }
                """.formatted(username, email, password));
        assertThat(response.statusCode()).isEqualTo(201);
    }

    private HttpResponse<String> postJson(String path, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> refresh(String refreshToken) throws Exception {
        return postJson("/api/v1/auth/refresh", """
                {"refreshToken": "%s"}
                """.formatted(refreshToken));
    }

    private HttpResponse<String> getWithBearer(String path, String bearerToken) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Authorization", "Bearer " + bearerToken)
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postAtBarrier(String path, String json, CyclicBarrier barrier) {
        try {
            barrier.await(5, TimeUnit.SECONDS);
            return postJson(path, json);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String sha256Hex(String value) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }
}
