package com.sebas.globalest.tour.infrastructure.adapter.in.web;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourPromotionNotAllowedException;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourAuthor;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.TourOccurrenceAvailability;
import com.sebas.globalest.tour.domain.model.TourPin;
import com.sebas.globalest.tour.domain.model.TourPins;
import com.sebas.globalest.tour.domain.model.TourSearchFilter;
import com.sebas.globalest.tour.domain.model.TourStop;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.in.CancelDepartureUseCase;
import com.sebas.globalest.tour.domain.port.in.CreateTourCommand;
import com.sebas.globalest.tour.domain.port.in.CreateTourUseCase;
import com.sebas.globalest.tour.domain.port.in.WithdrawTourUseCase;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import com.sebas.globalest.tour.domain.port.in.GetTourDetailUseCase;
import com.sebas.globalest.tour.domain.port.in.GetTourHistoryUseCase;
import com.sebas.globalest.tour.domain.port.in.ManageTourOccurrencesUseCase;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TourController.class)
@Import({SecurityConfig.class, JwtCodecConfig.class, ProblemDetailExceptionHandler.class})
class TourControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private CreateTourUseCase createTourUseCase;

    @MockitoBean
    private GetTourDetailUseCase getTourDetailUseCase;

    @MockitoBean
    private FindToursByRegionUseCase findToursByRegionUseCase;

    @MockitoBean
    private GetTourHistoryUseCase getTourHistoryUseCase;

    @MockitoBean
    private ManageTourOccurrencesUseCase manageTourOccurrencesUseCase;

    @MockitoBean
    private WithdrawTourUseCase withdrawTourUseCase;

    @MockitoBean
    private CancelDepartureUseCase cancelDepartureUseCase;

    @Test
    @DisplayName("POST /api/v1/tours con JWT COMPANY y promoted=true debe devolver 201 Created con cabecera Location")
    void shouldCreatePromotedTourForCompanyWithLocationHeader() throws Exception {
        UUID authorId = UuidV7.generate();
        Tour tour = sampleTour(authorId, AuthorRole.COMPANY, true);
        when(createTourUseCase.create(any())).thenReturn(tour);

        String body = """
                {
                  "name": "Tour Oficial Madrid",
                  "description": "Recorrido guiado",
                  "price": 25.00,
                  "durationMinutes": 120,
                  "latitude": 40.416775,
                  "longitude": -3.703790,
                  "capacity": 20,
                  "promoted": true
                }
                """;

        mockMvc.perform(post("/api/v1/tours")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(authorId, "COMPANY"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/tours/" + tour.getId()))
                .andExpect(jsonPath("$.id").value(tour.getId().toString()))
                .andExpect(jsonPath("$.authorRole").value("COMPANY"))
                .andExpect(jsonPath("$.promoted").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/tours con paradas debe pasarlas en orden y devolverlas numeradas desde 1")
    void shouldCreateTourWithOrderedStops() throws Exception {
        UUID authorId = UuidV7.generate();
        var madrid = new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790"));
        when(createTourUseCase.create(any())).thenReturn(Tour.create(
                authorId, AuthorRole.TRAVELER, "Ruta", "Paseo", BigDecimal.ZERO, Duration.ofHours(1), madrid, 10, false,
                List.of(), List.of(),
                List.of(new TourStop("Plaza Mayor", "Historia", madrid), new TourStop("Retiro", null, madrid)),
                Instant.parse("2026-12-17T10:00:00Z")
        ));

        mockMvc.perform(post("/api/v1/tours")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(authorId, "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tourBodyWithStops("""
                                {"name": "Plaza Mayor", "description": "Historia", "latitude": 40.4155, "longitude": -3.7074},
                                {"name": "Retiro", "latitude": 40.4172, "longitude": -3.6836}
                                """)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stops[0].position").value(1))
                .andExpect(jsonPath("$.stops[0].name").value("Plaza Mayor"))
                .andExpect(jsonPath("$.stops[1].position").value(2))
                .andExpect(jsonPath("$.stops[1].name").value("Retiro"));

        var captor = ArgumentCaptor.forClass(CreateTourCommand.class);
        verify(createTourUseCase).create(captor.capture());
        assertThat(captor.getValue().stops()).extracting(TourStop::name).containsExactly("Plaza Mayor", "Retiro");
    }

    @Test
    @DisplayName("POST /api/v1/tours con 21 paradas o con una parada inválida debe devolver 400 VALIDATION_ERROR")
    void shouldReturn400WhenStopsAreInvalid() throws Exception {
        String stop = "{\"name\": \"Sol\", \"latitude\": 40.4, \"longitude\": -3.7}";
        for (String stops : List.of(
                String.join(",", java.util.Collections.nCopies(21, stop)),
                "{\"name\": \" \", \"latitude\": 95, \"longitude\": -3.7}",
                "null"
        )) {
            mockMvc.perform(post("/api/v1/tours")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(UuidV7.generate(), "TRAVELER"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(tourBodyWithStops(stops)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.violations[0].field").value(containsString("stops")));
        }
        verifyNoInteractions(createTourUseCase);
    }

    private static String tourBodyWithStops(String stops) {
        return """
                {
                  "name": "Ruta", "description": "Paseo", "price": 0, "durationMinutes": 60,
                  "latitude": 40.416775, "longitude": -3.703790, "capacity": 10, "promoted": false,
                  "stops": [%s]
                }
                """.formatted(stops);
    }

    @Test
    @DisplayName("POST /api/v1/tours con JWT TRAVELER y promoted=false debe devolver 201 Created")
    void shouldCreateUnpromotedTourForTraveler() throws Exception {
        UUID authorId = UuidV7.generate();
        Tour tour = sampleTour(authorId, AuthorRole.TRAVELER, false);
        when(createTourUseCase.create(any())).thenReturn(tour);

        String body = """
                {
                  "name": "Ruta Comunitaria",
                  "description": "Paseo libre",
                  "price": 0.00,
                  "durationMinutes": 90,
                  "latitude": 40.416775,
                  "longitude": -3.703790,
                  "capacity": 10,
                  "promoted": false
                }
                """;

        mockMvc.perform(post("/api/v1/tours")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(authorId, "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorRole").value("TRAVELER"))
                .andExpect(jsonPath("$.promoted").value(false));
    }

    @Test
    @DisplayName("POST /api/v1/tours con JWT TRAVELER cuando lanza TourPromotionNotAllowedException debe devolver 403 TOUR_PROMOTION_NOT_ALLOWED")
    void shouldReturn403WhenTravelerTriesToPromoteTour() throws Exception {
        UUID authorId = UuidV7.generate();
        when(createTourUseCase.create(any())).thenThrow(new TourPromotionNotAllowedException());

        String body = """
                {
                  "name": "Ruta Promocionada",
                  "description": "Intento no permitido",
                  "price": 15.00,
                  "durationMinutes": 60,
                  "latitude": 40.416775,
                  "longitude": -3.703790,
                  "capacity": 10,
                  "promoted": true
                }
                """;

        mockMvc.perform(post("/api/v1/tours")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(authorId, "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("TOUR_PROMOTION_NOT_ALLOWED"));
    }

    @Test
    @DisplayName("POST /api/v1/tours sin JWT debe devolver 401 UNAUTHORIZED")
    void shouldReturn401WhenCreatingTourWithoutJwt() throws Exception {
        mockMvc.perform(post("/api/v1/tours")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        verifyNoInteractions(createTourUseCase);
    }

    @Test
    @DisplayName("POST /api/v1/tours con DTO inválido debe devolver 400 VALIDATION_ERROR con violations")
    void shouldReturn400WhenCreateTourDtoIsInvalid() throws Exception {
        UUID authorId = UuidV7.generate();
        String invalidBody = """
                {
                  "name": "   ",
                  "description": "Desc",
                  "price": -5.0,
                  "durationMinutes": 60,
                  "latitude": 95.0,
                  "longitude": -3.70,
                  "capacity": 0,
                  "promoted": false
                }
                """;

        mockMvc.perform(post("/api/v1/tours")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(authorId, "COMPANY"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.violations").isArray())
                .andExpect(jsonPath("$.violations", not(empty())));

        verifyNoInteractions(createTourUseCase);
    }

    @Test
    @DisplayName("GET /api/v1/tours/{id} anónimo sin cookie debe inicializar cookie HttpOnly globalest_guest_id y pasar GuestViewer")
    void shouldInitializeHttpOnlyGuestCookieWhenAnonymousViewsTourWithoutCookie() throws Exception {
        Tour tour = sampleTour(UuidV7.generate(), AuthorRole.COMPANY, true);
        when(getTourDetailUseCase.getById(eq(tour.getId()), any())).thenReturn(tour);

        mockMvc.perform(get("/api/v1/tours/{id}", tour.getId()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("globalest_guest_id=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")))
                .andExpect(jsonPath("$.id").value(tour.getId().toString()));

        ArgumentCaptor<ViewerId> viewerCaptor = ArgumentCaptor.forClass(ViewerId.class);
        verify(getTourDetailUseCase).getById(eq(tour.getId()), viewerCaptor.capture());
        assertThat(viewerCaptor.getValue()).isInstanceOf(ViewerId.GuestViewer.class);
    }

    @Test
    @DisplayName("GET /api/v1/tours/{id} anónimo con cookie corrupta debe reemplazarla por un UUID válido nuevo")
    void shouldReplaceCorruptedGuestCookieWithFreshUuid() throws Exception {
        Tour tour = sampleTour(UuidV7.generate(), AuthorRole.COMPANY, true);
        when(getTourDetailUseCase.getById(eq(tour.getId()), any())).thenReturn(tour);

        MvcResult result = mockMvc.perform(get("/api/v1/tours/{id}", tour.getId())
                        .cookie(new Cookie("globalest_guest_id", "corrupted-not-uuid")))
                .andExpect(status().isOk())
                .andReturn();

        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).isNotNull().contains("globalest_guest_id=");
        String cookieValue = setCookie.substring("globalest_guest_id=".length()).split(";")[0];
        assertThat(cookieValue).isNotEqualTo("corrupted-not-uuid");
        assertThat(UUID.fromString(cookieValue)).isNotNull();
    }

    @Test
    @DisplayName("GET /api/v1/tours/{id} con Bearer JWT válido no debe emitir cookie guest y debe pasar AuthenticatedViewer")
    void shouldUseAuthenticatedViewerAndNotEmitGuestCookieWhenBearerJwtPresent() throws Exception {
        UUID userId = UuidV7.generate();
        Tour tour = sampleTour(UuidV7.generate(), AuthorRole.COMPANY, true);
        when(getTourDetailUseCase.getById(eq(tour.getId()), any())).thenReturn(tour);

        mockMvc.perform(get("/api/v1/tours/{id}", tour.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(userId, "TRAVELER")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        ArgumentCaptor<ViewerId> viewerCaptor = ArgumentCaptor.forClass(ViewerId.class);
        verify(getTourDetailUseCase).getById(eq(tour.getId()), viewerCaptor.capture());
        assertThat(viewerCaptor.getValue()).isEqualTo(new ViewerId.AuthenticatedViewer(userId));
    }

    @Test
    @DisplayName("GET /api/v1/tours/{id} inexistente debe devolver 404 TOUR_NOT_FOUND")
    void shouldReturn404WhenTourNotFound() throws Exception {
        UUID missingId = UuidV7.generate();
        when(getTourDetailUseCase.getById(eq(missingId), any())).thenThrow(new TourNotFoundException(missingId));

        mockMvc.perform(get("/api/v1/tours/{id}", missingId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("TOUR_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /api/v1/tours/not-a-valid-uuid debe devolver 400 ProblemDetail")
    void shouldReturn400WhenPathVariableIsNotValidUuid() throws Exception {
        mockMvc.perform(get("/api/v1/tours/not-a-valid-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        verifyNoInteractions(getTourDetailUseCase);
    }

    @Test
    @DisplayName("GET /api/v1/tours/nearby sin lat o con radiusMeters=500000 debe devolver 400 ProblemDetail")
    void shouldReturn400WhenNearbyParamsAreInvalid() throws Exception {
        mockMvc.perform(get("/api/v1/tours/nearby").param("lon", "-3.70379"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(get("/api/v1/tours/nearby")
                        .param("lat", "40.416775")
                        .param("lon", "-3.703790")
                        .param("radiusMeters", "500000"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INVALID_ARGUMENT"));

        verifyNoInteractions(findToursByRegionUseCase);
    }

    @Test
    @DisplayName("GET /api/v1/tours/bbox con minLat > maxLat debe devolver 400 INVALID_ARGUMENT")
    void shouldReturn400WhenBoundingBoxIsInverted() throws Exception {
        mockMvc.perform(get("/api/v1/tours/bbox")
                        .param("minLat", "50")
                        .param("minLon", "-4")
                        .param("maxLat", "40")
                        .param("maxLon", "-3"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INVALID_ARGUMENT"));

        verifyNoInteractions(findToursByRegionUseCase);
    }

    @Test
    @DisplayName("GET /api/v1/tours/mine requiere JWT y devuelve los tours del autor autenticado")
    void shouldRequireAuthForMineAndReturnAuthorTours() throws Exception {
        mockMvc.perform(get("/api/v1/tours/mine"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        UUID authorId = UuidV7.generate();
        Tour tour = sampleTour(authorId, AuthorRole.COMPANY, true);
        when(findToursByRegionUseCase.findByAuthorId(authorId, 50)).thenReturn(List.of(tour));

        mockMvc.perform(get("/api/v1/tours/mine")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(authorId, "COMPANY")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(tour.getId().toString()))
                .andExpect(jsonPath("$[0].authorId").value(authorId.toString()));
    }

    @Test
    @DisplayName("POST /api/v1/tours/{id}/occurrences debe devolver 201 para autor y 403 si otro usuario lo intenta")
    void shouldCreateOccurrenceForAuthorAndRejectOthersWith403() throws Exception {
        UUID tourId = UuidV7.generate();
        UUID authorId = UuidV7.generate();
        UUID otherId = UuidV7.generate();
        LocalDate date = LocalDate.of(2027, 6, 1);
        LocalTime start = LocalTime.of(10, 0);
        LocalTime end = LocalTime.of(12, 0);
        TourOccurrence occurrence = TourOccurrence.create(
                tourId, date, start, end, 15, ZoneId.of("Europe/Madrid"), Instant.EPOCH
        );

        when(manageTourOccurrencesUseCase.addOccurrence(tourId, authorId, date, start, end, 15))
                .thenReturn(occurrence);
        when(manageTourOccurrencesUseCase.addOccurrence(tourId, otherId, date, start, end, 15))
                .thenThrow(new AccessDeniedException("Solo el autor del tour puede añadir horarios."));

        String body = """
                {
                  "date": "2027-06-01",
                  "startTime": "10:00:00",
                  "endTime": "12:00:00",
                  "capacity": 15
                }
                """;

        mockMvc.perform(post("/api/v1/tours/{id}/occurrences", tourId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(authorId, "COMPANY"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(occurrence.id().toString()))
                .andExpect(jsonPath("$.capacity").value(15));

        mockMvc.perform(post("/api/v1/tours/{id}/occurrences", tourId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(otherId, "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("GET /api/v1/tours/{id}/occurrences público debe devolver 200 OK con horarios")
    void shouldListOccurrencesPublicly() throws Exception {
        UUID tourId = UuidV7.generate();
        TourOccurrence occurrence = TourOccurrence.create(
                tourId, LocalDate.of(2027, 6, 1), LocalTime.of(10, 0), LocalTime.of(12, 0), 12,
                ZoneId.of("Europe/Madrid"), Instant.EPOCH
        );
        when(manageTourOccurrencesUseCase.listOccurrences(tourId)).thenReturn(List.of(new TourOccurrenceAvailability(occurrence, 5)));

        mockMvc.perform(get("/api/v1/tours/{id}/occurrences", tourId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(occurrence.id().toString()))
                .andExpect(jsonPath("$[0].tourId").value(tourId.toString()))
                .andExpect(jsonPath("$[0].capacity").value(12))
                .andExpect(jsonPath("$[0].availableSeats").value(7))
                .andExpect(jsonPath("$[0].startsAt").value("2027-06-01T08:00:00Z"));
    }

    @Test
    @DisplayName("GET /api/v1/tours/search con operadores estilo Google debe devolver 200 OK con authorUsername")
    void shouldSearchToursGloballyWithGoogleStyleOperatorsAndAuthorUsername() throws Exception {
        UUID authorId = UuidV7.generate();
        Tour tour = Tour.create(
                authorId,
                AuthorRole.COMPANY,
                "Ruta Tapas Centro",
                "Recorrido gastronómico económico",
                new BigDecimal("18.00"),
                Duration.ofMinutes(120),
                new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790")),
                12,
                true,
                List.of("Gastronomía"),
                List.of(),
                Instant.parse("2026-12-17T12:00:00Z")
        );
        TourSearchFilter expectedFilter = TourSearchFilter.parse("@sebas \"ruta tapas\" -caro", "Gastronomía", null);

        when(findToursByRegionUseCase.searchGlobal(expectedFilter, 20)).thenReturn(List.of(tour));
        when(findToursByRegionUseCase.resolveAuthors(List.of(authorId)))
                .thenReturn(Map.of(authorId, new TourAuthor("sebas_travel", "foto.jpg")));

        mockMvc.perform(get("/api/v1/tours/search")
                        .param("q", "@sebas \"ruta tapas\" -caro")
                        .param("category", "Gastronomía"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("globalest_guest_id=")))
                .andExpect(jsonPath("$[0].id").value(tour.getId().toString()))
                .andExpect(jsonPath("$[0].authorUsername").value("sebas_travel"))
                .andExpect(jsonPath("$[0].authorPhoto").value("foto.jpg"))
                .andExpect(jsonPath("$[0].categories[0]").value("gastronomia"));

        verify(findToursByRegionUseCase).searchGlobal(expectedFilter, 20);
    }

    @Test
    @DisplayName("GET /api/v1/tours/map público debe devolver pines ligeros con el total y sin cookie de invitado")
    void shouldReturnLightMapPins() throws Exception {
        var box = new GeoBoundingBox(
                new BigDecimal("40.3"), new BigDecimal("-3.8"),
                new BigDecimal("40.5"), new BigDecimal("-3.6")
        );
        Tour tour = sampleTour(UuidV7.generate(), AuthorRole.COMPANY, true);
        when(findToursByRegionUseCase.findPins(eq(box), any(), eq(200)))
                .thenReturn(new TourPins(List.of(TourPin.from(tour)), 12));

        mockMvc.perform(get("/api/v1/tours/map")
                        .param("minLat", "40.3")
                        .param("minLon", "-3.8")
                        .param("maxLat", "40.5")
                        .param("maxLon", "-3.6"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(jsonPath("$.total").value(12))
                .andExpect(jsonPath("$.tours[0].id").value(tour.getId().toString()))
                .andExpect(jsonPath("$.tours[0].durationMinutes").value(90))
                .andExpect(jsonPath("$.tours[0].imageUrls", empty()))
                .andExpect(jsonPath("$.tours[0].description").doesNotExist());
    }

    private Tour sampleTour(UUID authorId, AuthorRole role, boolean promoted) {
        Instant now = Instant.parse("2026-12-17T12:00:00Z");
        return Tour.create(
                authorId,
                role,
                "Tour Ejemplo",
                "Descripción de prueba",
                new BigDecimal("20.00"),
                Duration.ofMinutes(90),
                new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790")),
                15,
                promoted,
                now
        );
    }

    private String encodeJwt(UUID userId, String role) {
        Instant now = Instant.now();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(15)))
                .id(UuidV7.generate().toString())
                .claim("email", "tester@globalest.com")
                .claim("username", "tester")
                .claim("role", role)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
