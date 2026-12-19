package com.sebas.globalest.tour.infrastructure.adapter.in.web;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: el ayudante que averigua quién está mirando.
 *
 * <p>Para qué sirve: da una identidad anónima a los visitantes sin cuenta.
 *
 * <p>Por dentro: con JWT usa el id del usuario. Sin él, usa el id de una cookie que dura 30 días, y si
 * no hay cookie la crea.
 */
final class GuestViewerSupport {

    static final String GUEST_COOKIE_NAME = "globalest_guest_id";
    static final Duration GUEST_COOKIE_TTL = Duration.ofDays(30);

    private GuestViewerSupport() {
    }

    /**
     * Devuelve siempre una identidad: la del usuario, la de la cookie o una nueva.
     */
    // resolveOrCreateViewer, se nutre de Jwt, UuidV7, HttpServletRequest y HttpServletResponse para enviar (ViewerId) a -> TourController y GuestViewerSupport
    static ViewerId resolveOrCreateViewer(
            Jwt jwt,
            String rawGuestCookie,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        if (jwt != null && jwt.getSubject() != null) {
            UUID userId = parseUuid(jwt.getSubject())
                    .orElseThrow(InvalidCredentialsException::new);
            return new ViewerId.AuthenticatedViewer(userId);
        }

        UUID guestId = parseUuid(rawGuestCookie).orElseGet(UuidV7::generate);
        writeGuestCookie(guestId, request, response);
        return new ViewerId.GuestViewer(guestId);
    }

    /**
     * Igual que la anterior, pero si el invitado es nuevo devuelve vacío: no puede tener historial.
     */
    // resolveExistingOrInitGuestCookie, se nutre de Jwt, UuidV7, HttpServletRequest y HttpServletResponse para enviar (Optional<ViewerId>) a -> TourController
    static Optional<ViewerId> resolveExistingOrInitGuestCookie(
            Jwt jwt,
            String rawGuestCookie,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        if (jwt != null) {
            return Optional.of(resolveOrCreateViewer(jwt, null, request, response));
        }

        Optional<UUID> existingGuestId = parseUuid(rawGuestCookie);
        if (existingGuestId.isPresent()) {
            UUID guestId = existingGuestId.get();
            writeGuestCookie(guestId, request, response);
            return Optional.of(new ViewerId.GuestViewer(guestId));
        }

        writeGuestCookie(UuidV7.generate(), request, response);
        return Optional.empty();
    }

    // parseUuid, se nutre de String y UUID para enviar (Optional<UUID>) a -> GuestViewerSupport
    private static Optional<UUID> parseUuid(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(raw.strip()));
        } catch (IllegalArgumentException _) {
            return Optional.empty();
        }
    }

    /**
     * Escribe la cookie. httpOnly impide que el JavaScript de la página la lea, y secure la limita a
     * HTTPS cuando la web ya usa HTTPS.
     */
    // writeGuestCookie, se nutre de UUID, ResponseCookie, HttpServletRequest y HttpServletResponse para enviar (void) a -> GuestViewerSupport (cabecera Set-Cookie en HttpServletResponse)
    private static void writeGuestCookie(UUID guestId, HttpServletRequest request, HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(GUEST_COOKIE_NAME, guestId.toString())
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(GUEST_COOKIE_TTL)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
