package com.sebas.globalest.assistant.infrastructure.adapter.out.gemini;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Un servidor local que imita a Google: las pruebas no salen a internet.
 */
class FakeGemini implements AutoCloseable {

    record Request(String path, String key, JsonNode body) {
    }

    final JsonMapper json = JsonMapper.builder().build();
    final List<Request> requests = new CopyOnWriteArrayList<>();
    volatile int status = 200;
    volatile Function<JsonNode, String> answer = _ -> "{}";
    private final HttpServer server;

    FakeGemini() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            JsonNode body = json.readTree(exchange.getRequestBody().readAllBytes());
            requests.add(new Request(
                    exchange.getRequestURI().toString(), exchange.getRequestHeaders().getFirst("x-goog-api-key"), body));
            byte[] bytes = answer.apply(body).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    GeminiClient client() {
        return new GeminiClient("http://127.0.0.1:" + server.getAddress().getPort(), "clave-secreta", json);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
