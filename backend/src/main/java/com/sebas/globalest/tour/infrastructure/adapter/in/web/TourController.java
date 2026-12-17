package com.sebas.globalest.tour.infrastructure.adapter.in.web;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.in.CreateTourUseCase;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import com.sebas.globalest.tour.domain.port.in.GetTourDetailUseCase;
import com.sebas.globalest.tour.domain.port.in.GetTourHistoryUseCase;
import com.sebas.globalest.tour.domain.port.in.ManageTourOccurrencesUseCase;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.CreateOccurrenceRequestDto;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.NearbyTourResponseDto;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.OccurrenceResponseDto;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.TourRequestDto;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.TourResponseDto;
import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tours")
public class TourController {

    private final CreateTourUseCase createTourUseCase;
    private final GetTourDetailUseCase getTourDetailUseCase;
    private final FindToursByRegionUseCase findToursByRegionUseCase;
    private final GetTourHistoryUseCase getTourHistoryUseCase;
    private final ManageTourOccurrencesUseCase manageTourOccurrencesUseCase;

    public TourController(
            CreateTourUseCase createTourUseCase,
            GetTourDetailUseCase getTourDetailUseCase,
            FindToursByRegionUseCase findToursByRegionUseCase,
            GetTourHistoryUseCase getTourHistoryUseCase,
            ManageTourOccurrencesUseCase manageTourOccurrencesUseCase
    ) {
        this.createTourUseCase = createTourUseCase;
        this.getTourDetailUseCase = getTourDetailUseCase;
        this.findToursByRegionUseCase = findToursByRegionUseCase;
        this.getTourHistoryUseCase = getTourHistoryUseCase;
        this.manageTourOccurrencesUseCase = manageTourOccurrencesUseCase;
    }

    // create, se nutre de Jwt, TourRequestDto, CreateTourUseCase y TourResponseDto para enviar (ResponseEntity<TourResponseDto>) a -> Clientes HTTP / Frontend (POST /api/v1/tours)
    @PostMapping
    public ResponseEntity<TourResponseDto> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TourRequestDto request
    ) {
        UUID authorId = extractUserId(jwt);
        AuthorRole authorRole;
        try {
            String rawRole = jwt.getClaimAsString("role");
            if (rawRole == null || rawRole.isBlank()) {
                throw new InvalidCredentialsException();
            }
            authorRole = AuthorRole.valueOf(rawRole);
        } catch (IllegalArgumentException _) {
            throw new InvalidCredentialsException();
        }

        Tour created = createTourUseCase.create(request.toCommand(authorId, authorRole));
        return ResponseEntity
                .created(URI.create("/api/v1/tours/" + created.getId()))
                .body(TourResponseDto.from(created));
    }

    // findNearby, se nutre de GuestViewerSupport, GeoRadiusQuery, FindToursByRegionUseCase y NearbyTourResponseDto para enviar (ResponseEntity<List<NearbyTourResponseDto>>) a -> Clientes HTTP / Frontend (GET /api/v1/tours/nearby)
    @GetMapping("/nearby")
    public ResponseEntity<List<NearbyTourResponseDto>> findNearby(
            @RequestParam BigDecimal lat,
            @RequestParam BigDecimal lon,
            @RequestParam(defaultValue = "5000") double radiusMeters,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) String category,
            @AuthenticationPrincipal Jwt jwt,
            @CookieValue(name = GuestViewerSupport.GUEST_COOKIE_NAME, required = false) String guestCookie,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        GuestViewerSupport.resolveOrCreateViewer(jwt, guestCookie, httpRequest, httpResponse);
        var query = new GeoRadiusQuery(new GeoLocation(lat, lon), radiusMeters);
        String normalizedCategory = normalizeCategoryFilter(category);
        List<NearbyTourResponseDto> response = findToursByRegionUseCase.findNearby(query, limit).stream()
                .filter(item -> matchesCategory(item.tour(), normalizedCategory))
                .map(NearbyTourResponseDto::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    // findInBoundingBox, se nutre de GuestViewerSupport, GeoBoundingBox, FindToursByRegionUseCase y TourResponseDto para enviar (ResponseEntity<List<TourResponseDto>>) a -> Clientes HTTP / Frontend (GET /api/v1/tours/bbox)
    @GetMapping("/bbox")
    public ResponseEntity<List<TourResponseDto>> findInBoundingBox(
            @RequestParam BigDecimal minLat,
            @RequestParam BigDecimal minLon,
            @RequestParam BigDecimal maxLat,
            @RequestParam BigDecimal maxLon,
            @RequestParam(defaultValue = "50") int limit,
            @RequestParam(required = false) String category,
            @AuthenticationPrincipal Jwt jwt,
            @CookieValue(name = GuestViewerSupport.GUEST_COOKIE_NAME, required = false) String guestCookie,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        GuestViewerSupport.resolveOrCreateViewer(jwt, guestCookie, httpRequest, httpResponse);
        var box = new GeoBoundingBox(minLat, minLon, maxLat, maxLon);
        String normalizedCategory = normalizeCategoryFilter(category);
        List<TourResponseDto> response = findToursByRegionUseCase.findInBoundingBox(box, limit).stream()
                .filter(tour -> matchesCategory(tour, normalizedCategory))
                .map(TourResponseDto::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/mine")
    public ResponseEntity<List<TourResponseDto>> findMine(
            @RequestParam(defaultValue = "50") int limit,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID authorId = extractUserId(jwt);
        List<TourResponseDto> response = findToursByRegionUseCase.findByAuthorId(authorId, limit).stream()
                .map(TourResponseDto::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    // getHistory, se nutre de GuestViewerSupport, GetTourHistoryUseCase y TourResponseDto para enviar (ResponseEntity<List<TourResponseDto>>) a -> Clientes HTTP / Frontend (GET /api/v1/tours/history)
    @GetMapping("/history")
    public ResponseEntity<List<TourResponseDto>> getHistory(
            @RequestParam(defaultValue = "20") int limit,
            @AuthenticationPrincipal Jwt jwt,
            @CookieValue(name = GuestViewerSupport.GUEST_COOKIE_NAME, required = false) String guestCookie,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        if (limit < 1 || limit > 50) {
            throw new IllegalArgumentException("El límite del historial debe estar entre 1 y 50.");
        }
        Optional<ViewerId> viewerOpt = GuestViewerSupport.resolveExistingOrInitGuestCookie(
                jwt, guestCookie, httpRequest, httpResponse
        );
        if (viewerOpt.isEmpty()) {
            return ResponseEntity.ok(List.of());
        }
        List<TourResponseDto> response = getTourHistoryUseCase.getRecentHistory(viewerOpt.get(), limit).stream()
                .map(TourResponseDto::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    // getById, se nutre de GuestViewerSupport, GetTourDetailUseCase y TourResponseDto para enviar (ResponseEntity<TourResponseDto>) a -> Clientes HTTP / Frontend (GET /api/v1/tours/{id})
    @GetMapping("/{id}")
    public ResponseEntity<TourResponseDto> getById(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt,
            @CookieValue(name = GuestViewerSupport.GUEST_COOKIE_NAME, required = false) String guestCookie,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        ViewerId viewer = GuestViewerSupport.resolveOrCreateViewer(jwt, guestCookie, httpRequest, httpResponse);
        Tour tour = getTourDetailUseCase.getById(id, viewer);
        return ResponseEntity.ok(TourResponseDto.from(tour));
    }

    @PostMapping("/{id}/occurrences")
    public ResponseEntity<OccurrenceResponseDto> addOccurrence(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateOccurrenceRequestDto request
    ) {
        UUID requesterId = extractUserId(jwt);
        TourOccurrence created = manageTourOccurrencesUseCase.addOccurrence(
                id,
                requesterId,
                request.date(),
                request.startTime(),
                request.endTime(),
                request.capacity()
        );
        return ResponseEntity
                .created(URI.create("/api/v1/tours/" + id + "/occurrences"))
                .body(OccurrenceResponseDto.from(created));
    }

    @GetMapping("/{id}/occurrences")
    public ResponseEntity<List<OccurrenceResponseDto>> listOccurrences(@PathVariable UUID id) {
        List<OccurrenceResponseDto> response = manageTourOccurrencesUseCase.listOccurrences(id).stream()
                .map(OccurrenceResponseDto::from)
                .toList();
        return ResponseEntity.ok(response);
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

    private static String normalizeCategoryFilter(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        return category.strip().toLowerCase(Locale.ROOT);
    }

    private static boolean matchesCategory(Tour tour, String normalizedCategory) {
        return normalizedCategory == null || tour.getCategories().contains(normalizedCategory);
    }
}
