package com.sebas.globalest.tour.infrastructure.adapter.in.web;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourSearchFilter;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import com.sebas.globalest.tour.domain.port.in.GetTourDetailUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WebSeoController.class)
@Import({SecurityConfig.class, JwtCodecConfig.class, ProblemDetailExceptionHandler.class})
class WebSeoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetTourDetailUseCase getTourDetailUseCase;

    @MockitoBean
    private FindToursByRegionUseCase findToursByRegionUseCase;

    @Test
    @DisplayName("GET /robots.txt y /sitemap.xml son públicos")
    void shouldServeRobotsAndSitemap() throws Exception {
        Tour tour = sampleTour("Ruta Gòtic", "Descubriendo Barcelona");
        when(findToursByRegionUseCase.searchGlobal(TourSearchFilter.empty(), 100)).thenReturn(List.of(tour));

        mockMvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string(containsString("Disallow: /api/")))
                .andExpect(content().string(containsString("sitemap.xml")));

        mockMvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(content().string(containsString("/tour/" + tour.getId())));
    }

    @Test
    @DisplayName("GET /share/tour/{id} devuelve OpenGraph + JSON-LD escapando XSS y sin tocar historial Redis")
    void shouldServeEscapedSharePageWithoutRecordingHistory() throws Exception {
        Tour tour = sampleTour("Tour <script>alert(1)</script>", "Ruta </script><b>segura</b>");
        when(getTourDetailUseCase.getPublicTour(tour.getId())).thenReturn(tour);

        mockMvc.perform(get("/share/tour/{id}", tour.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("og:title")))
                .andExpect(content().string(containsString("\"@type\":\"TouristTrip\"")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))))
                .andExpect(content().string(not(containsString("</script><b>"))));

        verify(getTourDetailUseCase).getPublicTour(tour.getId());
    }

    private static Tour sampleTour(String name, String description) {
        return Tour.create(
                UuidV7.generate(),
                AuthorRole.TRAVELER,
                name,
                description,
                new BigDecimal("18.50"),
                Duration.ofHours(2),
                new GeoLocation(new BigDecimal("41.3835"), new BigDecimal("2.1764")),
                12,
                false,
                Instant.parse("2026-12-20T10:00:00Z")
        );
    }
}
