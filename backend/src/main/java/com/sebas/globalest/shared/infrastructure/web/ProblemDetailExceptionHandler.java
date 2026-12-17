package com.sebas.globalest.shared.infrastructure.web;

import com.sebas.globalest.tour.domain.exception.TourNotFoundException;
import com.sebas.globalest.tour.domain.exception.TourPromotionNotAllowedException;
import com.sebas.globalest.user.domain.exception.DuplicateEmailException;
import com.sebas.globalest.user.domain.exception.DuplicateUserDataException;
import com.sebas.globalest.user.domain.exception.DuplicateUsernameException;
import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import com.sebas.globalest.user.domain.exception.InvalidRefreshTokenException;
import com.sebas.globalest.user.domain.exception.UserNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@RestControllerAdvice
public class ProblemDetailExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ProblemDetailExceptionHandler.class);
    private static final String ERROR_TYPE_BASE = "https://api.globalest.com/errors/";

    @ExceptionHandler(DuplicateUserDataException.class)
    public ProblemDetail handleDuplicateUserData(DuplicateUserDataException ex) {
        String errorCode = switch (ex) {
            case DuplicateEmailException _ -> "DUPLICATE_EMAIL";
            case DuplicateUsernameException _ -> "DUPLICATE_USERNAME";
            default -> "DUPLICATE_USER_DATA";
        };
        return createProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), errorCode);
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ProblemDetail handleUserNotFound(UserNotFoundException ex) {
        return createProblemDetail(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "USER_NOT_FOUND");
    }

    @ExceptionHandler(TourNotFoundException.class)
    public ProblemDetail handleTourNotFound(TourNotFoundException ex) {
        return createProblemDetail(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "TOUR_NOT_FOUND");
    }

    @ExceptionHandler(TourPromotionNotAllowedException.class)
    public ProblemDetail handleTourPromotionNotAllowed(TourPromotionNotAllowedException ex) {
        return createProblemDetail(
                HttpStatus.FORBIDDEN,
                "Forbidden",
                ex.getMessage(),
                "TOUR_PROMOTION_NOT_ALLOWED"
        );
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException ex) {
        return createProblemDetail(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage(), "INVALID_CREDENTIALS");
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ProblemDetail handleInvalidRefreshToken(InvalidRefreshTokenException ex) {
        return createProblemDetail(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage(), "INVALID_REFRESH_TOKEN");
    }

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

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        return createProblemDetail(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), "INVALID_ARGUMENT");
    }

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

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return createProblemDetail(
                HttpStatus.FORBIDDEN,
                "Forbidden",
                "No tienes permisos para acceder a este recurso.",
                "ACCESS_DENIED"
        );
    }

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

    private ProblemDetail createProblemDetail(HttpStatus status, String title, String detail, String errorCode) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(ERROR_TYPE_BASE + errorCode.toLowerCase(Locale.ROOT)));
        problem.setTitle(title);
        problem.setProperty("errorCode", errorCode);
        return problem;
    }
}
