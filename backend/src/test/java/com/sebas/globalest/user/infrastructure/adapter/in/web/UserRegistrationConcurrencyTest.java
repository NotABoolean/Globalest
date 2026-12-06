package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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

import static org.assertj.core.api.AssertionsForInterfaceTypes.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserRegistrationConcurrencyIT {

    @LocalServerPort
    private int port;

    @Test
    @DisplayName("Dos registros simultáneos con el mismo email deben devolver exactamente un 201 y un 409")
    void shouldHandleConcurrentDuplicateEmailRegistration() {
        var url = URI.create("http://localhost:" + port + "/api/v1/users/register");
        var payload = """
                {
                  "username": "sebas_travel",
                  "email": "Sebas.Tovar@GLOBALEST.com",
                  "password": "Globalest2026!"
                }
                """;

        var client = HttpClient.newHttpClient();
        var barrier = new CyclicBarrier(2); // Espera a que ambos hilos estén listos

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var req1 = CompletableFuture.supplyAsync(() -> sendAtBarrier(client, url, payload, barrier), executor);
            var req2 = CompletableFuture.supplyAsync(() -> sendAtBarrier(client, url, payload, barrier), executor);

            List<Integer> statuses = List.of(req1.join(), req2.join());

            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        }
    }

    private int sendAtBarrier(HttpClient client, URI url, String json, CyclicBarrier barrier) {
        try {
            barrier.await(5, TimeUnit.SECONDS); // Timeout de seguridad para evitar bloqueos infinitos si un hilo muere
            var request = HttpRequest.newBuilder(url)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}