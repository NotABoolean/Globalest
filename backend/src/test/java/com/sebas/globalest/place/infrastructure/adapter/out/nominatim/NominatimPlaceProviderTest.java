package com.sebas.globalest.place.infrastructure.adapter.out.nominatim;

import com.sebas.globalest.place.domain.exception.PlaceSearchUnavailableException;
import com.sebas.globalest.place.domain.model.Place;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Habla con un servidor local que imita a Nominatim: las pruebas no salen a internet.
 */
class NominatimPlaceProviderTest {

    private HttpServer server;
    private volatile int status = 200;
    private volatile String body = "[]";
    private volatile String receivedQuery;
    private volatile String receivedUserAgent;

    private NominatimPlaceProvider provider;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/search", exchange -> {
            receivedQuery = exchange.getRequestURI().getQuery();
            receivedUserAgent = exchange.getRequestHeaders().getFirst("User-Agent");
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        provider = new NominatimPlaceProvider(
                "http://127.0.0.1:" + server.getAddress().getPort() + "/search", "prueba/1.0"
        );
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    @DisplayName("Convierte el resultado en un lugar, con un radio que cubre la ciudad")
    void shouldMapResult() {
        body = """
                [{"place_id":1,"name":"Madrid","lat":"40.4167","lon":"-3.7036",
                  "boundingbox":["40.3119","40.6437","-3.8889","-3.5179"]}]
                """;

        Place place = provider.lookUp("madrid & más").orElseThrow();

        assertThat(place.name()).isEqualTo("Madrid");
        assertThat(place.latitude()).isEqualTo(40.4167);
        assertThat(place.radiusMeters()).isBetween(18_000.0, 19_000.0);
        assertThat(receivedQuery).contains("q=madrid & más").contains("limit=1");
        assertThat(receivedUserAgent).isEqualTo("prueba/1.0");
    }

    @Test
    @DisplayName("El radio nunca baja de 5 km ni pasa de 100 km")
    void shouldClampRadius() {
        body = "[{\"name\":\"Plaza\",\"lat\":\"40\",\"lon\":\"-3\",\"boundingbox\":[\"40\",\"40.001\",\"-3\",\"-3\"]}]";
        assertThat(provider.lookUp("plaza").orElseThrow().radiusMeters()).isEqualTo(5_000);
        body = "[{\"name\":\"España\",\"lat\":\"40\",\"lon\":\"-3\",\"boundingbox\":[\"27\",\"43\",\"-18\",\"4\"]}]";
        assertThat(provider.lookUp("españa").orElseThrow().radiusMeters()).isEqualTo(100_000);
    }

    @Test
    @DisplayName("Sin resultados devuelve vacío")
    void shouldReturnEmptyWhenNothingMatches() {
        assertThat(provider.lookUp("xyz")).isEmpty();
    }

    @Test
    @DisplayName("Un error del servicio o una respuesta rara se convierten en \"no disponible\"")
    void shouldTranslateFailures() {
        status = 429;
        assertThatThrownBy(() -> provider.lookUp("madrid")).isInstanceOf(PlaceSearchUnavailableException.class);
        status = 200;
        body = "<html>mantenimiento</html>";
        assertThatThrownBy(() -> provider.lookUp("madrid")).isInstanceOf(PlaceSearchUnavailableException.class);
        server.stop(0);
        assertThatThrownBy(() -> provider.lookUp("madrid")).isInstanceOf(PlaceSearchUnavailableException.class);
    }
}
