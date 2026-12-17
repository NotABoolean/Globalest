package com.sebas.globalest.booking.infrastructure.adapter.in.web;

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
import java.util.UUID;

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

    @PostMapping
    public ResponseEntity<BookingResponseDto> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateBookingRequestDto request
    ) {
        UUID userId = extractUserId(jwt);
        Booking booking = createBookingUseCase.create(
                new CreateBookingCommand(request.tourId(), userId, request.seats(), idempotencyKey)
        );
        return ResponseEntity
                .created(URI.create("/api/v1/bookings/" + booking.getId()))
                .body(BookingResponseDto.from(booking));
    }

    @GetMapping("/me")
    public ResponseEntity<List<BookingResponseDto>> getMyBookings(
            @RequestParam(defaultValue = "20") int limit,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = extractUserId(jwt);
        List<BookingResponseDto> response = getMyBookingsUseCase.findByUser(userId, limit).stream()
                .map(BookingResponseDto::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<BookingResponseDto> cancel(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = extractUserId(jwt);
        Booking cancelled = cancelBookingUseCase.cancel(id, userId);
        return ResponseEntity.ok(BookingResponseDto.from(cancelled));
    }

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
