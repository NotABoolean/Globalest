package com.sebas.globalest.shared.infrastructure.web;

import com.sebas.globalest.assistant.domain.exception.AssistantLimitException;
import com.sebas.globalest.assistant.domain.exception.AssistantUnavailableException;
import com.sebas.globalest.booking.domain.exception.BookingCancellationNotAllowedException;
import com.sebas.globalest.booking.domain.exception.BookingNotFoundException;
import com.sebas.globalest.booking.domain.exception.DepartureAlreadyStartedException;
import com.sebas.globalest.booking.domain.exception.IdempotencyConflictException;
import com.sebas.globalest.booking.domain.exception.InsufficientCapacityException;
import com.sebas.globalest.booking.domain.exception.SelfBookingNotAllowedException;
import com.sebas.globalest.media.domain.exception.InvalidImageException;
import com.sebas.globalest.media.domain.exception.MediaProcessingBusyException;
import com.sebas.globalest.place.domain.exception.PlaceNotFoundException;
import com.sebas.globalest.place.domain.exception.PlaceSearchUnavailableException;
import com.sebas.globalest.review.domain.exception.DuplicateReviewException;
import com.sebas.globalest.review.domain.exception.SelfReviewNotAllowedException;
import com.sebas.globalest.tour.domain.exception.DepartureInProgressException;
import com.sebas.globalest.tour.domain.exception.DuplicateOccurrenceException;
import com.sebas.globalest.tour.domain.exception.ForceMajeureRequiredException;
import com.sebas.globalest.tour.domain.exception.OccurrenceNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourOwnershipRequiredException;
import com.sebas.globalest.tour.domain.exception.TourPromotionNotAllowedException;
import com.sebas.globalest.user.domain.exception.DuplicateCompanyNameException;
import com.sebas.globalest.user.domain.exception.DuplicateEmailException;
import com.sebas.globalest.user.domain.exception.DuplicateUserDataException;
import com.sebas.globalest.user.domain.exception.DuplicateUsernameException;
import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import com.sebas.globalest.user.domain.exception.InvalidRefreshTokenException;
import com.sebas.globalest.user.domain.exception.UserNotFoundException;
import com.sebas.globalest.user.domain.exception.WeakPasswordException;
import com.sebas.globalest.user.domain.exception.WrongPasswordException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Qué es: el traductor de errores de toda la API.
 *
 * <p>Para qué sirve: convierte cada excepción de Java en una respuesta HTTP clara, siempre con el
 * mismo formato (RFC 9457).
 *
 * <p>Por dentro: cuando un controlador falla, Spring busca aquí el método cuyo @ExceptionHandler
 * coincide con el error. Cada respuesta lleva un errorCode fijo, para que el frontend no dependa del
 * texto del mensaje.
 */
@RestControllerAdvice
public class ProblemDetailExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ProblemDetailExceptionHandler.class);

    /**
     * Datos repetidos al registrarse: responde 409 e indica cuál era el repetido (correo, usuario o
     * empresa).
     */
    // handleDuplicateUserData, se nutre de DuplicateUserDataException (DuplicateEmailException/DuplicateUsernameException/DuplicateCompanyNameException) y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (errores de RegisterUserService y UserPostgresAdapter vía UserController)
    @ExceptionHandler(DuplicateUserDataException.class)
    public ProblemDetail handleDuplicateUserData(DuplicateUserDataException ex) {
        String errorCode = switch (ex) {
            case DuplicateEmailException _ -> "DUPLICATE_EMAIL";
            case DuplicateUsernameException _ -> "DUPLICATE_USERNAME";
            case DuplicateCompanyNameException _ -> "DUPLICATE_COMPANY_NAME";
            default -> "DUPLICATE_USER_DATA";
        };
        return createProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), errorCode);
    }

    // handleUserNotFound, se nutre de UserNotFoundException y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (errores de GetUserProfileService vía UserController)
    @ExceptionHandler(UserNotFoundException.class)
    public ProblemDetail handleUserNotFound(UserNotFoundException ex) {
        return createProblemDetail(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "USER_NOT_FOUND");
    }

    // handleTourNotFound, se nutre de TourNotFoundException y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (errores de GetTourDetailService vía TourController)
    @ExceptionHandler(TourNotFoundException.class)
    public ProblemDetail handleTourNotFound(TourNotFoundException ex) {
        return createProblemDetail(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "TOUR_NOT_FOUND");
    }

    // handleTourPromotionNotAllowed, se nutre de TourPromotionNotAllowedException y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (errores de Tour vía TourController)
    @ExceptionHandler(TourPromotionNotAllowedException.class)
    public ProblemDetail handleTourPromotionNotAllowed(TourPromotionNotAllowedException ex) {
        return createProblemDetail(
                HttpStatus.FORBIDDEN,
                "Forbidden",
                ex.getMessage(),
                "TOUR_PROMOTION_NOT_ALLOWED"
        );
    }

    @ExceptionHandler(OccurrenceNotFoundException.class)
    public ProblemDetail handleOccurrenceNotFound(OccurrenceNotFoundException ex) {
        return createProblemDetail(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "OCCURRENCE_NOT_FOUND");
    }

    @ExceptionHandler(DepartureAlreadyStartedException.class)
    public ProblemDetail handleDepartureAlreadyStarted(DepartureAlreadyStartedException ex) {
        return createProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "DEPARTURE_ALREADY_STARTED");
    }

    @ExceptionHandler(PlaceNotFoundException.class)
    public ProblemDetail handlePlaceNotFound(PlaceNotFoundException ex) {
        return createProblemDetail(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "PLACE_NOT_FOUND");
    }

    @ExceptionHandler(PlaceSearchUnavailableException.class)
    public ProblemDetail handlePlaceSearchUnavailable(PlaceSearchUnavailableException ex) {
        log.warn("Place search unavailable", ex);
        return createProblemDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Service Unavailable",
                ex.getMessage(),
                "PLACE_SEARCH_UNAVAILABLE"
        );
    }

    /**
     * La IA no responde. El detalle técnico va al log; ese mensaje nunca lleva la frase del viajero.
     */
    @ExceptionHandler(AssistantUnavailableException.class)
    public ProblemDetail handleAssistantUnavailable(AssistantUnavailableException ex) {
        log.warn("Assistant unavailable: {}", ex.getMessage());
        return createProblemDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Service Unavailable",
                AssistantUnavailableException.PUBLIC_MESSAGE,
                "ASSISTANT_UNAVAILABLE"
        );
    }

    @ExceptionHandler(AssistantLimitException.class)
    public ProblemDetail handleAssistantLimit(AssistantLimitException ex) {
        return switch (ex.scope()) {
            case PERSONAL -> createProblemDetail(
                    HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", ex.getMessage(), "ASSISTANT_PERSONAL_LIMIT");
            case DAILY -> createProblemDetail(
                    HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", ex.getMessage(), "ASSISTANT_DAILY_LIMIT");
            case MONTHLY_BUDGET -> createProblemDetail(
                    HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", ex.getMessage(), "ASSISTANT_PAUSED");
        };
    }

    @ExceptionHandler(BookingNotFoundException.class)
    public ProblemDetail handleBookingNotFound(BookingNotFoundException ex) {
        return createProblemDetail(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "BOOKING_NOT_FOUND");
    }

    @ExceptionHandler(InsufficientCapacityException.class)
    public ProblemDetail handleInsufficientCapacity(InsufficientCapacityException ex) {
        return createProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "INSUFFICIENT_CAPACITY");
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ProblemDetail handleIdempotencyConflict(IdempotencyConflictException ex) {
        return createProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "IDEMPOTENCY_CONFLICT");
    }

    @ExceptionHandler(BookingCancellationNotAllowedException.class)
    public ProblemDetail handleBookingCancellationNotAllowed(BookingCancellationNotAllowedException ex) {
        return createProblemDetail(
                HttpStatus.CONFLICT,
                "Conflict",
                ex.getMessage(),
                "BOOKING_CANCELLATION_NOT_ALLOWED"
        );
    }

    @ExceptionHandler(SelfBookingNotAllowedException.class)
    public ProblemDetail handleSelfBookingNotAllowed(SelfBookingNotAllowedException ex) {
        return createProblemDetail(
                HttpStatus.valueOf(422),
                "Unprocessable Content",
                ex.getMessage(),
                "SELF_BOOKING_NOT_ALLOWED"
        );
    }

    @ExceptionHandler(DuplicateOccurrenceException.class)
    public ProblemDetail handleDuplicateOccurrence(DuplicateOccurrenceException ex) {
        return createProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "DUPLICATE_OCCURRENCE");
    }

    @ExceptionHandler(ForceMajeureRequiredException.class)
    public ProblemDetail handleForceMajeureRequired(ForceMajeureRequiredException ex) {
        return createProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "FORCE_MAJEURE_REQUIRED");
    }

    @ExceptionHandler(DepartureInProgressException.class)
    public ProblemDetail handleDepartureInProgress(DepartureInProgressException ex) {
        return createProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "DEPARTURE_IN_PROGRESS");
    }

    @ExceptionHandler(DuplicateReviewException.class)
    public ProblemDetail handleDuplicateReview(DuplicateReviewException ex) {
        return createProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "DUPLICATE_REVIEW");
    }

    @ExceptionHandler(SelfReviewNotAllowedException.class)
    public ProblemDetail handleSelfReviewNotAllowed(SelfReviewNotAllowedException ex) {
        return createProblemDetail(
                HttpStatus.valueOf(422),
                "Unprocessable Content",
                ex.getMessage(),
                "SELF_REVIEW_NOT_ALLOWED"
        );
    }

    @ExceptionHandler(InvalidImageException.class)
    public ProblemDetail handleInvalidImage(InvalidImageException ex) {
        return createProblemDetail(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), "INVALID_IMAGE");
    }

    /**
     * Demasiadas fotos procesándose a la vez: responde 503 y dice cuándo volver a intentarlo.
     */
    @ExceptionHandler(MediaProcessingBusyException.class)
    public ResponseEntity<ProblemDetail> handleMediaProcessingBusy(MediaProcessingBusyException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "2")
                .body(createProblemDetail(
                        HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", ex.getMessage(), "MEDIA_PROCESSING_BUSY"
                ));
    }

    // handleInvalidCredentials, se nutre de InvalidCredentialsException y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (errores de LoginService, UserController, TourController y GuestViewerSupport)
    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException ex) {
        return createProblemDetail(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage(), "INVALID_CREDENTIALS");
    }

    // handleInvalidRefreshToken, se nutre de InvalidRefreshTokenException y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (errores de RefreshTokenService vía AuthController)
    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ProblemDetail handleInvalidRefreshToken(InvalidRefreshTokenException ex) {
        return createProblemDetail(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage(), "INVALID_REFRESH_TOKEN");
    }

    /**
     * Redis está caído: responde 503, "inténtalo más tarde". La causa se guarda en el log y no se
     * enseña al cliente.
     */
    // handleRedisUnavailable, se nutre de RedisConnectionFailureException y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (fallos de Redis en AuthController y TourController)
    @ExceptionHandler(RedisConnectionFailureException.class)
    public ProblemDetail handleRedisUnavailable(RedisConnectionFailureException ex) {
        log.error("Redis unavailable", ex);
        return createProblemDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Service Unavailable",
                "El servicio de sesiones no está disponible temporalmente.",
                "SERVICE_UNAVAILABLE"
        );
    }

    /**
     * Una regla del dominio no se cumple, por ejemplo una empresa sin nombre: responde 400.
     */
    // handleIllegalArgument, se nutre de IllegalArgumentException y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (errores de validación de dominio/servicios en UserController, AuthController y TourController)
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        return createProblemDetail(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), "INVALID_ARGUMENT");
    }

    /**
     * Fallan las anotaciones de validación del JSON: responde 400 con la lista de campos incorrectos,
     * para que el formulario pueda señalarlos.
     */
    // handleMethodArgumentNotValid, se nutre de MethodArgumentNotValidException (BindingResult/FieldError) y createProblemDetail para enviar (ResponseEntity<Object>) a -> Spring MVC / Clientes HTTP (errores @Valid en UserController, AuthController y TourController)
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        ProblemDetail problem = createProblemDetail(
                HttpStatus.BAD_REQUEST,
                "Validation Failed",
                "Uno o más campos de la petición no son válidos.",
                "VALIDATION_ERROR"
        );

        List<Map<String, String>> violations = ex.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> Map.of(
                        "field", fieldError.getField(),
                        "message", Objects.requireNonNullElse(fieldError.getDefaultMessage(), "Valor inválido")
                ))
                .toList();

        problem.setProperty("violations", violations);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    @ExceptionHandler(WeakPasswordException.class)
    public ProblemDetail handleWeakPassword(WeakPasswordException ex) {
        return createProblemDetail(
                HttpStatus.valueOf(422),
                "Unprocessable Content",
                ex.getMessage(),
                "WEAK_PASSWORD"
        );
    }

    @ExceptionHandler(WrongPasswordException.class)
    public ProblemDetail handleWrongPassword(WrongPasswordException ex) {
        return createProblemDetail(
                HttpStatus.valueOf(422),
                "Unprocessable Content",
                ex.getMessage(),
                "WRONG_PASSWORD"
        );
    }

    /**
     * Dos operaciones han chocado: o alguien cambió la fila antes, o PostgreSQL cortó una espera mutua. En los dos
     * casos no se ha guardado nada y basta con repetir.
     */
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ProblemDetail handleConcurrencyFailure(ConcurrencyFailureException ex) {
        return createProblemDetail(
                HttpStatus.CONFLICT,
                "Conflict",
                "El recurso ha sido modificado por otra operación concurrente. Actualiza e inténtalo de nuevo.",
                "CONCURRENT_MODIFICATION"
        );
    }

    @ExceptionHandler(TourOwnershipRequiredException.class)
    public ProblemDetail handleTourOwnershipRequired(TourOwnershipRequiredException ex) {
        return createProblemDetail(
                HttpStatus.FORBIDDEN,
                "Forbidden",
                ex.getMessage(),
                "ACCESS_DENIED"
        );
    }

    // handleAccessDenied, se nutre de AccessDeniedException y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (denegaciones de acceso en controladores)
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return createProblemDetail(
                HttpStatus.FORBIDDEN,
                "Forbidden",
                "No tienes permisos para acceder a este recurso.",
                "ACCESS_DENIED"
        );
    }

    /**
     * Red de seguridad para cualquier error inesperado: responde 500 con un texto genérico. El detalle
     * va solo al log, porque podría dar pistas a un atacante.
     */
    // handleUnhandledException, se nutre de Exception y createProblemDetail para enviar (ProblemDetail) a -> Spring MVC / Clientes HTTP (respaldo global de errores no controlados)
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnhandledException(Exception ex) {
        log.error("Unhandled exception", ex);
        return createProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal Server Error",
                "Ha ocurrido un error interno inesperado.",
                "INTERNAL_SERVER_ERROR"
        );
    }

    /**
     * Monta el cuerpo del error. Lo usan todos los métodos de arriba para que el formato no varíe.
     */
    // createProblemDetail, se nutre de HttpStatus, ProblemDetail y ERROR_TYPE_BASE para enviar (ProblemDetail) a -> ProblemDetailExceptionHandler (todos los @ExceptionHandler y handleMethodArgumentNotValid)
    private ProblemDetail createProblemDetail(HttpStatus status, String title, String detail, String errorCode) {
        return ProblemDetailWriter.create(status, title, detail, errorCode);
    }
}
