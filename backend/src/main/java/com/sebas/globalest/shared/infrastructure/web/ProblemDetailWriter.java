package com.sebas.globalest.shared.infrastructure.web;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;

/**
 * Qué es: la fábrica única de respuestas de error RFC 9457 ({@code ProblemDetail}).
 *
 * <p>Para qué sirve: evita repetir la URI base, el saneado de {@code instance} y el volcado JSON en
 * filtros de seguridad, limitador de peticiones y el manejador global de excepciones.
 */
public final class ProblemDetailWriter {

    public static final String ERROR_TYPE_BASE = "https://api.globalest.com/errors/";

    private ProblemDetailWriter() {
    }

    public static ProblemDetail create(HttpStatus status, String title, String detail, String errorCode) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(ERROR_TYPE_BASE + errorCode.toLowerCase(Locale.ROOT)));
        problem.setTitle(title);
        problem.setProperty("errorCode", errorCode);
        return problem;
    }

    public static URI safeUri(String requestUri) {
        try {
            return URI.create(requestUri);
        } catch (IllegalArgumentException | NullPointerException _) {
            return URI.create("/");
        }
    }

    public static void write(
            HttpServletResponse response,
            JsonMapper jsonMapper,
            HttpStatus status,
            String title,
            String detail,
            String requestUri,
            String errorCode
    ) throws IOException {
        ProblemDetail problem = create(status, title, detail, errorCode);
        problem.setInstance(safeUri(requestUri));
        writeBody(response, jsonMapper, status, problem);
    }

    public static void writeBody(
            HttpServletResponse response,
            JsonMapper jsonMapper,
            HttpStatus status,
            ProblemDetail problem
    ) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getWriter(), problem);
    }
}
