package com.sebas.globalest.booking.infrastructure.adapter.in.web;

import com.sebas.globalest.booking.domain.model.BookedTour;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.port.in.CancelBookingUseCase;
import com.sebas.globalest.booking.domain.port.in.CreateBookingCommand;
import com.sebas.globalest.booking.domain.port.in.CreateBookingUseCase;
import com.sebas.globalest.booking.domain.port.in.GetMyBookingsUseCase;
import com.sebas.globalest.booking.infrastructure.adapter.in.web.dto.BookingResponseDto;
import com.sebas.globalest.booking.infrastructure.adapter.in.web.dto.CreateBookingRequestDto;
import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Qué es: el controlador que atiende las peticiones sobre reservas (/api/v1/bookings).
 *
 * <p>Para qué sirve: traduce entre HTTP y los casos de uso. Todas sus rutas exigen sesión.
 *
 * <p>Por dentro: quién reserva sale siempre del JWT, nunca del JSON recibido.
 */
@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final CreateBookingUseCase createBookingUseCase;
    private final CancelBookingUseCase cancelBookingUseCase;
    private final GetMyBookingsUseCase getMyBookingsUseCase;

    public BookingController(
            CreateBookingUseCase createBookingUseCase,
            CancelBookingUseCase cancelBookingUseCase,
            GetMyBookingsUseCase getMyBookingsUseCase
    ) {
        this.createBookingUseCase = createBookingUseCase;
        this.cancelBookingUseCase = cancelBookingUseCase;
        this.getMyBookingsUseCase = getMyBookingsUseCase;
    }

    /**
     * Reserva plazas. La cabecera Idempotency-Key es opcional, pero conviene enviarla para que un
     * doble clic no reserve dos veces.
     */
    @PostMapping
    public ResponseEntity<BookingResponseDto> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateBookingRequestDto request
    ) {
        UUID userId = extractUserId(jwt);
        Booking booking = createBookingUseCase.create(
                new CreateBookingCommand(request.occurrenceId(), userId, request.seats(), idempotencyKey)
        );
        return ResponseEntity
                .created(URI.create("/api/v1/bookings/" + booking.getId()))
                .body(BookingResponseDto.from(booking));
    }

    /**
     * Las reservas de quien hace la petición.
     */
    @GetMapping("/me")
    public ResponseEntity<List<BookingResponseDto>> getMyBookings(
            @RequestParam(defaultValue = "20") int limit,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = extractUserId(jwt);
        List<Booking> bookings = getMyBookingsUseCase.findByUser(userId, limit);
        Map<UUID, BookedTour> tours = getMyBookingsUseCase.findTours(bookings);
        List<BookingResponseDto> response = bookings.stream()
                .map(booking -> BookingResponseDto.from(booking, tours.get(booking.getTourId())))
                .toList();
        return ResponseEntity.ok(response);
    }

    /**
     * Cancela una reserva propia.
     */
    @PostMapping("/{id}/cancel")
    public ResponseEntity<BookingResponseDto> cancel(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = extractUserId(jwt);
        Booking cancelled = cancelBookingUseCase.cancel(id, userId);
        return ResponseEntity.ok(BookingResponseDto.from(cancelled));
    }

    /**
     * Saca el id del usuario del JWT. Si falta o no es válido, responde 401.
     */
    private UUID extractUserId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new InvalidCredentialsException();
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException _) {
            throw new InvalidCredentialsException();
        }
    }
}
