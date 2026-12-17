package com.sebas.globalest.tour.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TourSearchFilterTest {

    private static final GeoLocation MADRID = new GeoLocation(
            new BigDecimal("40.416775"), new BigDecimal("-3.703790")
    );
    private static final Instant NOW = Instant.parse("2026-12-17T12:00:00Z");

    @Test
    @DisplayName("Debe normalizar categorías y búsquedas sin distinguir tildes ni mayúsculas")
    void shouldNormalizeAccentsAndCaseInCategoriesAndQueries() {
        Tour tour = sampleTour(
                "Ruta Gastronómica por Madrid",
                "Degustación de tapas tradicionales en el centro histórico",
                List.of("Gastronomía", "CULTURA")
        );

        assertThat(tour.getCategories()).containsExactly("gastronomia", "cultura");

        TourSearchFilter byAccentedUpperCategory = TourSearchFilter.parse(null, "GASTRONOMÍA", null);
        TourSearchFilter byWildcard = TourSearchFilter.parse("gastro*", null, null);
        TourSearchFilter byNormalizedCatOperator = TourSearchFilter.parse("cat:Cultúra", null, null);

        assertThat(byAccentedUpperCategory.matches(tour, "sebas_travel")).isTrue();
        assertThat(byWildcard.matches(tour, "sebas_travel")).isTrue();
        assertThat(byNormalizedCatOperator.matches(tour, "sebas_travel")).isTrue();
    }

    @Test
    @DisplayName("Debe soportar operadores estilo Google: frase exacta, -exclusión, @username, user:, cat:, AND y wildcard *")
    void shouldSupportGoogleStyleOperatorsAndWildcards() {
        Tour matchingTour = sampleTour(
                "Ruta Tapas Lavapiés",
                "Recorrido nocturno económico de tapas y vinos en Madrid",
                List.of("Gastronomía", "Nocturno")
        );
        Tour excludedPriceTour = sampleTour(
                "Ruta Tapas Lavapiés",
                "Menú caro de alta cocina",
                List.of("Gastronomía")
        );
        Tour wrongAuthorTour = sampleTour(
                "Ruta Tapas Lavapiés",
                "Tapas y vinos en Madrid",
                List.of("Gastronomía")
        );

        TourSearchFilter complex = TourSearchFilter.parse(
                "@sebas_travel \"ruta tapas\" cat:gastronomia *mad* -caro -\"alta cocina\"",
                null,
                null
        );

        assertThat(complex.matches(matchingTour, "Sebas_Travel")).isTrue();
        assertThat(complex.matches(excludedPriceTour, "Sebas_Travel")).isFalse();
        assertThat(complex.matches(wrongAuthorTour, "otro_guia")).isFalse();

        TourSearchFilter byUserPrefix = TourSearchFilter.parse("user:sebas", null, null);
        assertThat(byUserPrefix.matches(matchingTour, "sebas_travel")).isTrue();
        assertThat(byUserPrefix.matches(matchingTour, "maria")).isFalse();
    }

    @Test
    @DisplayName("Debe rechazar consultas mayores de 200 caracteres y caracteres de control inseguros en Tour")
    void shouldRejectOverlongSearchQueryAndUnsafeControlCharacters() {
        String overlong = "a".repeat(TourSearchFilter.MAX_QUERY_LENGTH + 1);
        assertThatThrownBy(() -> TourSearchFilter.parse(overlong, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("200");

        assertThatThrownBy(() -> sampleTour("Tour\u0000Malicioso", "Descripción válida", List.of("Cultura")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("control");

        assertThatThrownBy(() -> sampleTour("Tour válido", "Desc\u0007control", List.of("Cultura")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("control");

        assertThatThrownBy(() -> sampleTour("Tour válido", "Descripción válida", List.of("Cat\u007F")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("control");
    }

    private static Tour sampleTour(String name, String description, List<String> categories) {
        return Tour.create(
                UuidV7.generate(),
                AuthorRole.COMPANY,
                name,
                description,
                new BigDecimal("25.00"),
                Duration.ofMinutes(90),
                MADRID,
                15,
                false,
                categories,
                List.of(),
                NOW
        );
    }
}
