package com.sebas.globalest.shared.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;

/**
 * Qué es: el limitador de peticiones (rate limiting) por IP apoyado en Redis.
 *
 * <p>Para qué sirve: frena la fuerza bruta en el login, el registro masivo y el abuso de rutas caras
 * (Argon2id, búsquedas de lugares en Nominatim y subida/recodificación de imágenes).
 *
 * <p>Por dentro: ejecuta un script Lua atómico en Redis (INCR + PEXPIRE en el primer golpe) para que
 * varias instancias del backend compartan el mismo contador sin condiciones de carrera. Si Redis no está
 * disponible de forma puntual, registra un aviso y deja pasar la petición para no tirar toda la API.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final String KEY_PREFIX = "globalest:ratelimit:";

    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> INCREMENT_SCRIPT = buildScript();

    private record Rule(String bucket, HttpMethod method, String path, long maxRequests, Duration window) {
        boolean matches(HttpServletRequest request) {
            return method.name().equalsIgnoreCase(request.getMethod())
                    && path.equals(request.getRequestURI());
        }
    }

    private static final List<Rule> RULES = List.of(
            new Rule("auth-login", HttpMethod.POST, "/api/v1/auth/login", 10, Duration.ofMinutes(1)),
            new Rule("users-register", HttpMethod.POST, "/api/v1/users/register", 5, Duration.ofMinutes(1)),
            new Rule("auth-refresh", HttpMethod.POST, "/api/v1/auth/refresh", 30, Duration.ofMinutes(1)),
            new Rule("places-search", HttpMethod.GET, "/api/v1/places", 20, Duration.ofMinutes(1)),
            new Rule("media-upload", HttpMethod.POST, "/api/v1/media/tours", 15, Duration.ofMinutes(1))
    );

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final JsonMapper jsonMapper;
    private final boolean enabled;

    public RateLimitFilter(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            JsonMapper jsonMapper,
            @Value("${globalest.security.rate-limit.enabled:true}") boolean enabled
    ) {
        this.redisTemplateProvider = redisTemplateProvider;
        this.jsonMapper = jsonMapper;
        this.enabled = enabled;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        Rule rule = findMatchingRule(request);
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
        if (redisTemplate == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = resolveClientIp(request);
        String key = KEY_PREFIX + rule.bucket() + ":" + clientIp;

        try {
            @SuppressWarnings("unchecked")
            List<Long> result = redisTemplate.execute(
                    INCREMENT_SCRIPT,
                    List.of(key),
                    String.valueOf(rule.window().toMillis())
            );
            if (result != null && result.size() >= 2) {
                long count = result.get(0);
                long ttlMs = result.get(1);
                if (count > rule.maxRequests()) {
                    long retryAfterSeconds = Math.max(1L, (ttlMs + 999L) / 1000L);
                    writeTooManyRequests(response, request.getRequestURI(), retryAfterSeconds);
                    return;
                }
            }
        } catch (RuntimeException ex) {
            log.warn("No se pudo aplicar rate limit en Redis para {} (se permite la petición): {}",
                    rule.bucket(), ex.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private static Rule findMatchingRule(HttpServletRequest request) {
        for (Rule rule : RULES) {
            if (rule.matches(request)) {
                return rule;
            }
        }
        return null;
    }

    private static String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr;
    }

    private void writeTooManyRequests(
            HttpServletResponse response,
            String requestUri,
            long retryAfterSeconds
    ) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS,
                "Demasiadas peticiones. Espera unos segundos antes de volver a intentarlo."
        );
        problem.setType(URI.create("https://api.globalest.com/errors/rate_limit_exceeded"));
        problem.setTitle("Too Many Requests");
        problem.setInstance(safeUri(requestUri));
        problem.setProperty("errorCode", "RATE_LIMIT_EXCEEDED");
        problem.setProperty("retryAfterSeconds", retryAfterSeconds);

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getWriter(), problem);
    }

    private static URI safeUri(String requestUri) {
        try {
            return URI.create(requestUri);
        } catch (IllegalArgumentException | NullPointerException _) {
            return URI.create("/");
        }
    }

    @SuppressWarnings("rawtypes")
    private static DefaultRedisScript<List> buildScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setResultType(List.class);
        script.setScriptText("""
                local current = redis.call('INCR', KEYS[1])
                if current == 1 then
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                end
                local ttl = redis.call('PTTL', KEYS[1])
                if ttl < 0 then
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                    ttl = tonumber(ARGV[1])
                end
                return {current, ttl}
                """);
        return script;
    }
}
