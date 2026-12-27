package com.sebas.globalest.tour.infrastructure.adapter.in.web;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoBoundingBox;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.GeoRadiusQuery;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourAuthor;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import com.sebas.globalest.tour.domain.model.TourOccurrenceAvailability;
import com.sebas.globalest.tour.domain.model.TourSearchFilter;
import com.sebas.globalest.tour.domain.model.TourWithDistance;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.in.CancelDepartureUseCase;
import com.sebas.globalest.tour.domain.port.in.CreateTourUseCase;
import com.sebas.globalest.tour.domain.port.in.WithdrawTourUseCase;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import com.sebas.globalest.tour.domain.port.in.GetTourDetailUseCase;
import com.sebas.globalest.tour.domain.port.in.GetTourHistoryUseCase;
import com.sebas.globalest.tour.domain.port.in.ManageTourOccurrencesUseCase;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.CreateOccurrenceRequestDto;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.ForceMajeureRequestDto;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.NearbyTourResponseDto;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.OccurrenceResponseDto;
import com.sebas.globalest.tour.infrastructure.adapter.in.web.dto.TourMapResponseDto;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: el controlador que atiende las peticiones sobre tours (/api/v1/tours).
 *
 * <p>Para qué sirve: traduce entre HTTP y los casos de uso: publicar, buscar, ver la ficha, historial
 * y horarios.
 *
 * <p>Por dentro: buscar y ver está abierto a todos; publicar exige sesión. A los invitados se les da
 * una cookie para poder recordar su historial.
 */
@RestController
@RequestMapping("/api/v1/tours")
public class TourController {

    private final CreateTourUseCase createTourUseCase;
    private final GetTourDetailUseCase getTourDetailUseCase;
    private final FindToursByRegionUseCase findToursByRegionUseCase;
    private final GetTourHistoryUseCase getTourHistoryUseCase;
    private final ManageTourOccurrencesUseCase manageTourOccurrencesUseCase;
    private final WithdrawTourUseCase withdrawTourUseCase;
    private final CancelDepartureUseCase cancelDepartureUseCase;

    public TourController(
            CreateTourUseCase createTourUseCase,
            GetTourDetailUseCase getTourDetailUseCase,
            FindToursByRegionUseCase findToursByRegionUseCase,
            GetTourHistoryUseCase getTourHistoryUseCase,
            ManageTourOccurrencesUseCase manageTourOccurrencesUseCase,
            WithdrawTourUseCase withdrawTourUseCase,
            CancelDepartureUseCase cancelDepartureUseCase
    ) {
        this.createTourUseCase = createTourUseCase;
        this.getTourDetailUseCase = getTourDetailUseCase;
        this.findToursByRegionUseCase = findToursByRegionUseCase;
        this.getTourHistoryUseCase = getTourHistoryUseCase;
        this.manageTourOccurrencesUseCase = manageTourOccurrencesUseCase;
        this.withdrawTourUseCase = withdrawTourUseCase;
        this.cancelDepartureUseCase = cancelDepartureUseCase;
    }

    /**
     * Publica un tour. El autor y su rol se leen del JWT, nunca del JSON recibido.
     */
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

    /**
     * Tours alrededor de un punto, con su distancia. "q" es el texto del buscador.
     */
    // findNearby, se nutre de GuestViewerSupport, GeoRadiusQuery, FindToursByRegionUseCase y NearbyTourResponseDto para enviar (ResponseEntity<List<NearbyTourResponseDto>>) a -> Clientes HTTP / Frontend (GET /api/v1/tours/nearby)
    @GetMapping("/nearby")
    public ResponseEntity<List<NearbyTourResponseDto>> findNearby(
            @RequestParam BigDecimal lat,
            @RequestParam BigDecimal lon,
            @RequestParam(defaultValue = "5000") double radiusMeters,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @AuthenticationPrincipal Jwt jwt,
            @CookieValue(name = GuestViewerSupport.GUEST_COOKIE_NAME, required = false) String guestCookie,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        GuestViewerSupport.resolveOrCreateViewer(jwt, guestCookie, httpRequest, httpResponse);
        var query = new GeoRadiusQuery(new GeoLocation(lat, lon), radiusMeters);
        var filter = TourSearchFilter.parse(q, category, null);
        List<TourWithDistance> items = findToursByRegionUseCase.findNearby(query, filter, limit);
        Map<UUID, TourAuthor> authors = items.isEmpty()
                ? Map.of()
                : findToursByRegionUseCase.resolveAuthors(
                        items.stream().map(item -> item.tour().getAuthorId()).distinct().toList()
                );
        List<NearbyTourResponseDto> response = items.stream()
                .map(item -> NearbyTourResponseDto.from(item, authors.get(item.tour().getAuthorId())))
                .toList();
        return ResponseEntity.ok(response);
    }

    /**
     * Tours dentro del recuadro visible del mapa.
     */
    // findInBoundingBox, se nutre de GuestViewerSupport, GeoBoundingBox, FindToursByRegionUseCase y TourResponseDto para enviar (ResponseEntity<List<TourResponseDto>>) a -> Clientes HTTP / Frontend (GET /api/v1/tours/bbox)
    @GetMapping("/bbox")
    public ResponseEntity<List<TourResponseDto>> findInBoundingBox(
            @RequestParam BigDecimal minLat,
            @RequestParam BigDecimal minLon,
            @RequestParam BigDecimal maxLat,
            @RequestParam BigDecimal maxLon,
            @RequestParam(defaultValue = "50") int limit,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @AuthenticationPrincipal Jwt jwt,
            @CookieValue(name = GuestViewerSupport.GUEST_COOKIE_NAME, required = false) String guestCookie,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        GuestViewerSupport.resolveOrCreateViewer(jwt, guestCookie, httpRequest, httpResponse);
        var box = new GeoBoundingBox(minLat, minLon, maxLat, maxLon);
        var filter = TourSearchFilter.parse(q, category, null);
        List<Tour> tours = findToursByRegionUseCase.findInBoundingBox(box, filter, limit);
        return ResponseEntity.ok(toTourResponses(tours));
    }

    /**
     * Los pines del mapa: a diferencia de /bbox y /nearby, devuelve solo los campos que se pintan en
     * el pin/tarjeta y además el "total" real de la zona. Así la aplicación sabe si ya llegaron todos
     * los tours y evita volver a preguntar al mover el mapa unos píxeles. No deja cookie de invitado,
     * porque mover el mapa no equivale a abrir la ficha de un tour.
     */
    // findPins, se nutre de GeoBoundingBox, TourSearchFilter, FindToursByRegionUseCase y TourMapResponseDto para enviar (TourMapResponseDto) a -> Clientes HTTP / Frontend (GET /api/v1/tours/map)
    @GetMapping("/map")
    public TourMapResponseDto findPins(
            @RequestParam BigDecimal minLat,
            @RequestParam BigDecimal minLon,
            @RequestParam BigDecimal maxLat,
            @RequestParam BigDecimal maxLon,
            @RequestParam(defaultValue = "200") int limit,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category
    ) {
        var box = new GeoBoundingBox(minLat, minLon, maxLat, maxLon);
        return TourMapResponseDto.from(
                findToursByRegionUseCase.findPins(box, TourSearchFilter.parse(q, category, null), limit)
        );
    }

    /**
     * Tours de todo el mundo que encajen con el texto, la categoría o el autor.
     */
    @GetMapping("/search")
    public ResponseEntity<List<TourResponseDto>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String author,
            @RequestParam(defaultValue = "20") int limit,
            @AuthenticationPrincipal Jwt jwt,
            @CookieValue(name = GuestViewerSupport.GUEST_COOKIE_NAME, required = false) String guestCookie,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        GuestViewerSupport.resolveOrCreateViewer(jwt, guestCookie, httpRequest, httpResponse);
        var filter = TourSearchFilter.parse(q, category, author);
        List<Tour> tours = findToursByRegionUseCase.searchGlobal(filter, limit);
        return ResponseEntity.ok(toTourResponses(tours));
    }

    /**
     * Los tours publicados por quien hace la petición.
     */
    @GetMapping("/mine")
    public ResponseEntity<List<TourResponseDto>> findMine(
            @RequestParam(defaultValue = "50") int limit,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID authorId = extractUserId(jwt);
        List<Tour> tours = findToursByRegionUseCase.findByAuthorId(authorId, limit);
        return ResponseEntity.ok(toTourResponses(tours));
    }

    /**
     * Los últimos tours vistos. Un invitado nuevo recibe su cookie y una lista vacía.
     */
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
        List<Tour> tours = getTourHistoryUseCase.getRecentHistory(viewerOpt.get(), limit);
        return ResponseEntity.ok(toTourResponses(tours));
    }

    /**
     * La ficha de un tour. Al pedirla, la visita queda apuntada en el historial.
     */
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
        TourAuthor author = findToursByRegionUseCase.resolveAuthors(List.of(tour.getAuthorId()))
                .get(tour.getAuthorId());
        return ResponseEntity.ok(TourResponseDto.from(tour, author));
    }

    /**
     * Retira un tour y cancela sus reservas próximas. Solo puede hacerlo su autor. Si alguien sale en menos de 7
     * días hay que alegar causa mayor.
     */
    // withdraw, se nutre de Jwt, ForceMajeureRequestDto y WithdrawTourUseCase para enviar (ResponseEntity<Void>) a -> Clientes HTTP / Frontend (POST /api/v1/tours/{id}/withdraw)
    @PostMapping("/{id}/withdraw")
    public ResponseEntity<Void> withdraw(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody(required = false) ForceMajeureRequestDto request
    ) {
        withdrawTourUseCase.withdraw(id, extractUserId(jwt), ForceMajeureRequestDto.toDomain(request));
        return ResponseEntity.noContent().build();
    }

    /**
     * Añade un horario. Solo puede hacerlo el autor del tour.
     */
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
                .body(OccurrenceResponseDto.from(new TourOccurrenceAvailability(created, 0)));
    }

    /**
     * Cancela una salida y sus reservas. Con menos de 7 días y plazas reservadas hay que alegar causa mayor.
     */
    // cancelOccurrence, se nutre de Jwt, ForceMajeureRequestDto y CancelDepartureUseCase para enviar (ResponseEntity<Void>) a -> Clientes HTTP / Frontend (POST /api/v1/tours/{id}/occurrences/{occurrenceId}/cancel)
    @PostMapping("/{id}/occurrences/{occurrenceId}/cancel")
    public ResponseEntity<Void> cancelOccurrence(
            @PathVariable UUID id,
            @PathVariable UUID occurrenceId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody(required = false) ForceMajeureRequestDto request
    ) {
        cancelDepartureUseCase.cancel(id, occurrenceId, extractUserId(jwt), ForceMajeureRequestDto.toDomain(request));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/occurrences")
    public ResponseEntity<List<OccurrenceResponseDto>> listOccurrences(@PathVariable UUID id) {
        List<OccurrenceResponseDto> response = manageTourOccurrencesUseCase.listOccurrences(id).stream()
                .map(OccurrenceResponseDto::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    /**
     * Convierte los tours en JSON y les añade el nombre y la foto de su autor.
     */
    private List<TourResponseDto> toTourResponses(List<Tour> tours) {
        if (tours.isEmpty()) {
            return List.of();
        }
        Map<UUID, TourAuthor> authors = findToursByRegionUseCase.resolveAuthors(
                tours.stream().map(Tour::getAuthorId).distinct().toList()
        );
        return tours.stream()
                .map(tour -> TourResponseDto.from(tour, authors.get(tour.getAuthorId())))
                .toList();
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
