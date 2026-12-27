package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.TestcontainersConfiguration;
import com.sebas.globalest.user.infrastructure.adapter.out.persistence.repository.SpringDataUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserRegistrationConcurrencyTest {

    @LocalServerPort
    private int port;

    @Autowired
    private SpringDataUserRepository springDataUserRepository;

    @Test
    @DisplayName("Dos registros simultáneos con el mismo email deben devolver exactamente un 201 y un 409 DUPLICATE_EMAIL")
    void shouldHandleConcurrentDuplicateEmailRegistration() {
        var url = URI.create("http://localhost:" + port + "/api/v1/users/register");
        var payload1 = """
                {
                  "username": "sebas_email_1",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "secondLastName": "García",
                  "email": "Sebas.Email@GLOBALEST.com",
                  "password": "gato-negro-2026!",
                  "role": "TRAVELER"
                }
                """;
        var payload2 = """
                {
                  "username": "sebas_email_2",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "secondLastName": "García",
                  "email": "sebas.email@globalest.com",
                  "password": "gato-negro-2026!",
                  "role": "TRAVELER"
                }
                """;

        var client = HttpClient.newHttpClient();
        var barrier = new CyclicBarrier(2);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var req1 = CompletableFuture.supplyAsync(() -> sendAtBarrier(client, url, payload1, barrier), executor);
            var req2 = CompletableFuture.supplyAsync(() -> sendAtBarrier(client, url, payload2, barrier), executor);

            List<HttpResponse<String>> responses = List.of(req1.join(), req2.join());

            assertThat(responses).extracting(HttpResponse::statusCode)
                    .containsExactlyInAnyOrder(201, 409);

            HttpResponse<String> conflictResponse = responses.stream()
                    .filter(r -> r.statusCode() == 409)
                    .findFirst()
                    .orElseThrow();

            assertThat(conflictResponse.headers().firstValue("Content-Type").orElse(""))
                    .contains("application/problem+json");
            assertThat(conflictResponse.body()).contains("DUPLICATE_EMAIL");
        }
    }

    @Test
    @DisplayName("Dos registros simultáneos con el mismo username deben devolver exactamente un 201 y un 409 DUPLICATE_USERNAME")
    void shouldHandleConcurrentDuplicateUsernameRegistration() {
        var url = URI.create("http://localhost:" + port + "/api/v1/users/register");
        var payload1 = """
                {
                  "username": "shared_traveler",
                  "firstName": "Viajero",
                  "lastName": "Uno",
                  "email": "user1@globalest.com",
                  "password": "gato-negro-2026!",
                  "role": "TRAVELER"
                }
                """;
        var payload2 = """
                {
                  "username": "shared_traveler",
                  "firstName": "Viajero",
                  "lastName": "Dos",
                  "email": "user2@globalest.com",
                  "password": "gato-negro-2026!",
                  "role": "TRAVELER"
                }
                """;

        var client = HttpClient.newHttpClient();
        var barrier = new CyclicBarrier(2);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var req1 = CompletableFuture.supplyAsync(() -> sendAtBarrier(client, url, payload1, barrier), executor);
            var req2 = CompletableFuture.supplyAsync(() -> sendAtBarrier(client, url, payload2, barrier), executor);

            List<HttpResponse<String>> responses = List.of(req1.join(), req2.join());

            assertThat(responses).extracting(HttpResponse::statusCode)
                    .containsExactlyInAnyOrder(201, 409);

            HttpResponse<String> conflictResponse = responses.stream()
                    .filter(r -> r.statusCode() == 409)
                    .findFirst()
                    .orElseThrow();

            assertThat(conflictResponse.headers().firstValue("Content-Type").orElse(""))
                    .contains("application/problem+json");
            assertThat(conflictResponse.body()).contains("DUPLICATE_USERNAME");
        }
    }

    @Test
    @DisplayName("Dos empresas simultáneas llamadas \"Llama\" y \"  LLAMA \" deben devolver un 201 y un 409 DUPLICATE_COMPANY_NAME")
    void shouldHandleConcurrentDuplicateCompanyNameRegistration() {
        var url = URI.create("http://localhost:" + port + "/api/v1/users/register");
        var payload1 = """
                {
                  "username": "llama_one",
                  "firstName": "Llama",
                  "lastName": "Uno",
                  "email": "llama1@globalest.com",
                  "password": "gato-negro-2026!",
                  "role": "COMPANY",
                  "companyName": "Llama"
                }
                """;
        var payload2 = """
                {
                  "username": "llama_two",
                  "firstName": "Llama",
                  "lastName": "Dos",
                  "email": "llama2@globalest.com",
                  "password": "gato-negro-2026!",
                  "role": "COMPANY",
                  "companyName": "  LLAMA "
                }
                """;

        var client = HttpClient.newHttpClient();
        var barrier = new CyclicBarrier(2);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var req1 = CompletableFuture.supplyAsync(() -> sendAtBarrier(client, url, payload1, barrier), executor);
            var req2 = CompletableFuture.supplyAsync(() -> sendAtBarrier(client, url, payload2, barrier), executor);

            List<HttpResponse<String>> responses = List.of(req1.join(), req2.join());

            assertThat(responses).extracting(HttpResponse::statusCode)
                    .containsExactlyInAnyOrder(201, 409);

            HttpResponse<String> conflictResponse = responses.stream()
                    .filter(r -> r.statusCode() == 409)
                    .findFirst()
                    .orElseThrow();

            assertThat(conflictResponse.body()).contains("DUPLICATE_COMPANY_NAME");
            assertThat(springDataUserRepository.findAll().stream()
                    .filter(u -> "llama".equals(u.getCompanyName())))
                    .hasSize(1);
        }
    }

    @Test
    @DisplayName("Payload de registro inválido debe devolver 400 VALIDATION_ERROR con violations en ProblemDetail")
    void shouldReturn400ProblemDetailOnInvalidRegistrationPayload() throws Exception {
        var url = URI.create("http://localhost:" + port + "/api/v1/users/register");
        var invalidPayload = """
                {
                  "username": "valid_user",
                  "firstName": "   ",
                  "lastName": "Tovar",
                  "email": "bad-email",
                  "password": "short",
                  "role": null
                }
                """;

        var client = HttpClient.newHttpClient();
        var request = HttpRequest.newBuilder(url)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(invalidPayload))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .contains("application/problem+json");
        assertThat(response.body()).contains("VALIDATION_ERROR", "violations");
    }

    @Test
    @DisplayName("Debe persistir en PostgreSQL email normalizado, passwordHash Argon2id y version 0L")
    void shouldPersistHashedPasswordNormalizedEmailAndVersionInPostgres() throws Exception {
        var url = URI.create("http://localhost:" + port + "/api/v1/users/register");
        var payload = """
                {
                  "username": "persist_check",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "secondLastName": "García",
                  "email": "Persist.Check@GLOBALEST.com",
                  "password": "MySecurePass2026!",
                  "role": "TRAVELER"
                }
                """;

        var client = HttpClient.newHttpClient();
        var request = HttpRequest.newBuilder(url)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.body()).doesNotContain("MySecurePass2026!");

        var persisted = springDataUserRepository.findAll().stream()
                .filter(u -> "persist_check".equals(u.getUsername()))
                .findFirst()
                .orElseThrow();

        assertThat(persisted.getEmail()).isEqualTo("persist.check@globalest.com");
        assertThat(persisted.getPasswordHash()).startsWith("$argon2id$");
        assertThat(persisted.getPasswordHash()).isNotEqualTo("MySecurePass2026!");
        assertThat(persisted.getVersion()).isEqualTo(0L);
    }

    private HttpResponse<String> sendAtBarrier(HttpClient client, URI url, String json, CyclicBarrier barrier) {
        try {
            barrier.await(5, TimeUnit.SECONDS);
            var request = HttpRequest.newBuilder(url)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
