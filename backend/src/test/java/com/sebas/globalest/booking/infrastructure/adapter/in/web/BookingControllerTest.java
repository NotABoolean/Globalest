package com.sebas.globalest.booking.infrastructure.adapter.in.web;

import com.sebas.globalest.booking.BookingTestData;
import com.sebas.globalest.booking.domain.exception.BookingCancellationNotAllowedException;
import com.sebas.globalest.booking.domain.exception.BookingNotFoundException;
import com.sebas.globalest.booking.domain.exception.IdempotencyConflictException;
import com.sebas.globalest.booking.domain.exception.InsufficientCapacityException;
import com.sebas.globalest.booking.domain.exception.SelfBookingNotAllowedException;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.domain.model.TourBookingTarget;
import com.sebas.globalest.booking.domain.port.in.CancelBookingUseCase;
import com.sebas.globalest.booking.domain.port.in.CreateBookingCommand;
import com.sebas.globalest.booking.domain.port.in.CreateBookingUseCase;
import com.sebas.globalest.booking.domain.port.in.GetMyBookingsUseCase;
import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BookingController.class)
@Import({SecurityConfig.class, JwtCodecConfig.class, ProblemDetailExceptionHandler.class})
class BookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private CreateBookingUseCase createBookingUseCase;

    @MockitoBean
    private CancelBookingUseCase cancelBookingUseCase;

    @MockitoBean
    private GetMyBookingsUseCase getMyBookingsUseCase;

    @Test
    @DisplayName("POST /api/v1/bookings con JWT e Idempotency-Key debe devolver 201 Created y cabecera Location")
    void shouldCreateBookingWithJwtAndIdempotencyKey() throws Exception {
        UUID userId = UuidV7.generate();
        UUID tourId = UuidV7.generate();
        var target = BookingTestData.target(tourId, UuidV7.generate(), 10, new BigDecimal("20.00"));
        Booking booking = Booking.create(target, userId, 2, 0, "idem-web-1", Instant.parse("2026-12-17T14:30:00Z"));
        when(createBookingUseCase.create(any())).thenReturn(booking);

        String body = """
                {
                  "occurrenceId": "%s",
                  "seats": 2
                }
                """.formatted(target.departure().occurrenceId());

        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(userId))
                        .header("Idempotency-Key", "idem-web-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/bookings/" + booking.getId()))
                .andExpect(jsonPath("$.id").value(booking.getId().toString()))
                .andExpect(jsonPath("$.tourId").value(tourId.toString()))
                .andExpect(jsonPath("$.seats").value(2))
                .andExpect(jsonPath("$.totalPrice").value(40.0))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.departure.date").value("2027-06-01"))
                .andExpect(jsonPath("$.departure.timeZone").value("Europe/Madrid"))
                .andExpect(jsonPath("$.departure.startsAt").value("2027-06-01T08:00:00Z"))
                .andExpect(jsonPath("$.cancellableUntil").value("2027-05-31T08:00:00Z"));

        verify(createBookingUseCase).create(new CreateBookingCommand(target.departure().occurrenceId(), userId, 2, "idem-web-1"));
    }

    @Test
    @DisplayName("POST /api/v1/bookings sin JWT debe devolver 401 UNAUTHORIZED")
    void shouldReturn401WhenCreatingBookingWithoutJwt() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        verifyNoInteractions(createBookingUseCase);
    }

    @Test
    @DisplayName("POST /api/v1/bookings con DTO inválido debe devolver 400 VALIDATION_ERROR")
    void shouldReturn400WhenCreateBookingDtoIsInvalid() throws Exception {
        String invalidBody = """
                {
                  "occurrenceId": null,
                  "seats": 0
                }
                """;

        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(UuidV7.generate()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        verifyNoInteractions(createBookingUseCase);
    }

    @Test
    @DisplayName("POST /api/v1/bookings con InsufficientCapacityException debe devolver 409 INSUFFICIENT_CAPACITY")
    void shouldReturn409WhenCapacityIsInsufficient() throws Exception {
        UUID tourId = UuidV7.generate();
        when(createBookingUseCase.create(any()))
                .thenThrow(new InsufficientCapacityException(tourId, 1, 3));

        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(UuidV7.generate()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"occurrenceId\":\"%s\",\"seats\":3}".formatted(tourId)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_CAPACITY"));
    }

    @Test
    @DisplayName("POST /api/v1/bookings con IdempotencyConflictException debe devolver 409 IDEMPOTENCY_CONFLICT")
    void shouldReturn409WhenIdempotencyConflicts() throws Exception {
        UUID tourId = UuidV7.generate();
        when(createBookingUseCase.create(any()))
                .thenThrow(new IdempotencyConflictException("Conflicto de clave de idempotencia."));

        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(UuidV7.generate()))
                        .header("Idempotency-Key", "dup-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"occurrenceId\":\"%s\",\"seats\":2}".formatted(tourId)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_CONFLICT"));
    }

    @Test
    @DisplayName("POST /api/v1/bookings con SelfBookingNotAllowedException debe devolver 422 SELF_BOOKING_NOT_ALLOWED")
    void shouldReturn422WhenSelfBookingAttempted() throws Exception {
        UUID tourId = UuidV7.generate();
        when(createBookingUseCase.create(any())).thenThrow(new SelfBookingNotAllowedException());

        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(UuidV7.generate()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"occurrenceId\":\"%s\",\"seats\":1}".formatted(tourId)))
                .andExpect(status().is(422))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("SELF_BOOKING_NOT_ALLOWED"));
    }

    @Test
    @DisplayName("POST /api/v1/bookings/{id}/cancel válido debe devolver 200 OK con status CANCELLED")
    void shouldCancelBookingAndReturn200Cancelled() throws Exception {
        UUID userId = UuidV7.generate();
        var target = BookingTestData.target(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        Instant now = Instant.parse("2026-12-17T14:30:00Z");
        Booking booking = Booking.create(target, userId, 2, 0, now);
        booking.cancel(userId, now.plusSeconds(30));

        when(cancelBookingUseCase.cancel(booking.getId(), userId)).thenReturn(booking);

        mockMvc.perform(post("/api/v1/bookings/{id}/cancel", booking.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(booking.getId().toString()))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("POST /api/v1/bookings/{id}/cancel con BookingNotFoundException (404) y BookingCancellationNotAllowedException (409)")
    void shouldReturn404And409OnCancelErrors() throws Exception {
        UUID userId = UuidV7.generate();
        UUID missingId = UuidV7.generate();
        UUID otherId = UuidV7.generate();

        when(cancelBookingUseCase.cancel(missingId, userId)).thenThrow(new BookingNotFoundException(missingId));
        when(cancelBookingUseCase.cancel(otherId, userId))
                .thenThrow(new BookingCancellationNotAllowedException("Solo el titular puede cancelar."));

        mockMvc.perform(post("/api/v1/bookings/{id}/cancel", missingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(userId)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("BOOKING_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/bookings/{id}/cancel", otherId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(userId)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("BOOKING_CANCELLATION_NOT_ALLOWED"));
    }

    @Test
    @DisplayName("GET /api/v1/bookings/me con JWT debe devolver 200 OK con las reservas del usuario")
    void shouldReturnMyBookingsWithJwt() throws Exception {
        UUID userId = UuidV7.generate();
        var target = BookingTestData.target(UuidV7.generate(), UuidV7.generate(), 10, BigDecimal.TEN);
        Booking booking = Booking.create(target, userId, 2, 0, Instant.parse("2026-12-17T14:30:00Z"));
        when(getMyBookingsUseCase.findByUser(userId, 20)).thenReturn(List.of(booking));

        mockMvc.perform(get("/api/v1/bookings/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(booking.getId().toString()))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
    }

    private String encodeJwt(UUID userId) {
        Instant now = Instant.now();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(15)))
                .id(UuidV7.generate().toString())
                .claim("email", "traveler@globalest.com")
                .claim("username", "traveler")
                .claim("role", "TRAVELER")
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
