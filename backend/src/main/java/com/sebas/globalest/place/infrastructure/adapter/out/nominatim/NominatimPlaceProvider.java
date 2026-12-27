package com.sebas.globalest.place.infrastructure.adapter.out.nominatim;

import com.sebas.globalest.place.domain.exception.PlaceSearchUnavailableException;
import com.sebas.globalest.place.domain.model.Place;
import com.sebas.globalest.place.domain.port.out.PlaceProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Qué es: la conexión con Nominatim, el buscador de lugares gratuito de OpenStreetMap.
 *
 * <p>Para qué sirve: sabe dónde están ciudades, barrios, plazas y monumentos de todo el mundo.
 *
 * <p>Por dentro: se pide un solo resultado, el más importante. Los tiempos de espera cortos evitan que
 * nuestras peticiones se queden colgadas si el servicio falla. Nominatim exige que cada aplicación se
 * identifique en la cabecera User-Agent; el nombre se configura con PLACES_USER_AGENT.
 */
@Component
public class NominatimPlaceProvider implements PlaceProvider {

    private static final double METERS_PER_LATITUDE_DEGREE = 111_000;

    private final RestClient client;

    public NominatimPlaceProvider(
            @Value("${globalest.places.nominatim-url}") String url,
            @Value("${globalest.places.user-agent}") String userAgent
    ) {
        var requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()
        );
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder()
                .baseUrl(url)
                .defaultHeader(HttpHeaders.USER_AGENT, userAgent)
                .defaultHeader(HttpHeaders.ACCEPT_LANGUAGE, "es")
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public Optional<Place> lookUp(String query) {
        return lookUp(query, "es");
    }

    @Override
    public Optional<Place> lookUp(String query, String language) {
        String lang = (language == null || language.isBlank()) ? "es" : language;
        try {
            List<Hit> hits = client.get()
                    .uri(uri -> uri
                            .queryParam("q", "{q}")
                            .queryParam("format", "jsonv2")
                            .queryParam("limit", 1)
                            .build(query))
                    .header(HttpHeaders.ACCEPT_LANGUAGE, lang)
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<Hit>>() {
                    });
            return hits == null ? Optional.empty() : hits.stream().findFirst().map(hit -> hit.toPlace(query));
        } catch (RestClientException | IllegalArgumentException ex) {
            // Sin respuesta, con un error o con datos que no se entienden: para quien busca es lo mismo.
            throw new PlaceSearchUnavailableException(ex);
        }
    }

    /**
     * Un resultado de Nominatim. boundingbox es el recuadro que ocupa el lugar: sur, norte, oeste y este.
     * Calcula el radio con el mayor entre alto (latitud) y ancho (longitud corregida por el coseno).
     */
    private record Hit(String name, double lat, double lon, List<Double> boundingbox) {

        Place toPlace(String query) {
            double radius;
            if (boundingbox == null || boundingbox.size() < 2) {
                radius = Place.MIN_RADIUS_METERS;
            } else {
                double latRadius = Math.abs(boundingbox.get(1) - boundingbox.get(0)) / 2 * METERS_PER_LATITUDE_DEGREE;
                double lonRadius = boundingbox.size() >= 4
                        ? Math.abs(boundingbox.get(3) - boundingbox.get(2)) / 2
                                * METERS_PER_LATITUDE_DEGREE
                                * Math.max(0.1, Math.cos(Math.toRadians(lat)))
                        : 0.0;
                radius = Math.max(latRadius, lonRadius);
            }
            return new Place(name == null || name.isBlank() ? query : name, lat, lon, radius);
        }
    }
}
