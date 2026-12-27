package com.sebas.globalest.shared.infrastructure.security;

import com.sebas.globalest.shared.infrastructure.web.ProblemDetailWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * Qué es: el portero de la API.
 *
 * <p>Para qué sirve: decide qué rutas son públicas y cuáles exigen haber iniciado sesión.
 *
 * <p>Por dentro: hay dos listas de reglas. La primera (@Order(1)) solo mira /actuator, donde están las
 * métricas. La segunda (@Order(2)) mira todo lo demás. Si una petición no encaja con ninguna regla
 * pública, se exige sesión.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * Protege las métricas. El estado de salud es público; el resto solo lo lee quien traiga el token
     * secreto que usa Prometheus.
     */
    // actuatorSecurityFilterChain, se nutre de HttpSecurity, JsonMapper y scrapeToken para proteger /actuator/** con secreto en tiempo constante
    @Bean
    @Order(1)
    public SecurityFilterChain actuatorSecurityFilterChain(
            HttpSecurity http,
            JsonMapper jsonMapper,
            @Value("${globalest.security.metrics.scrape-token:}") String scrapeToken
    ) throws Exception {
        AuthenticationEntryPoint entryPoint = authenticationEntryPoint(jsonMapper);
        AccessDeniedHandler deniedHandler = accessDeniedHandler(jsonMapper);

        return http
                .securityMatcher("/actuator/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler)
                )
                .addFilterBefore(new OncePerRequestFilter() {
                    @Override
                    protected void doFilterInternal(
                            HttpServletRequest request,
                            HttpServletResponse response,
                            FilterChain filterChain
                    ) throws ServletException, IOException {
                        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
                        if (header != null
                                && header.startsWith("Bearer ")
                                && scrapeToken != null
                                && !scrapeToken.isBlank()) {
                            String provided = header.substring("Bearer ".length());
                            // Hasheamos ambos con SHA-256 antes de comparar: así MessageDigest.isEqual
                            // compara siempre 32 bytes y ni siquiera filtra la longitud del token.
                            if (MessageDigest.isEqual(
                                    sha256(provided),
                                    sha256(scrapeToken)
                            )) {
                                var auth = new UsernamePasswordAuthenticationToken(
                                        "prometheus-scraper",
                                        null,
                                        List.of(new SimpleGrantedAuthority("ROLE_METRICS_SCRAPER"))
                                );
                                SecurityContextHolder.getContext().setAuthentication(auth);
                            }
                        }
                        filterChain.doFilter(request, response);
                    }
                }, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /**
     * Reglas de la API. STATELESS significa que el servidor no recuerda sesiones: cada petición trae
     * su JWT. Como el navegador no envía ese token por su cuenta, se desactiva la protección CSRF.
     * Importa el orden: /tours/mine va antes que /tours/** para que siga siendo privada.
     */
    // securityFilterChain, se nutre de HttpSecurity y JsonMapper para enviar (SecurityFilterChain) a -> Spring Security (filtro HTTP global)
    @Bean
    public RateLimitFilter rateLimitFilter(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            JsonMapper jsonMapper,
            @Value("${globalest.security.rate-limit.enabled:true}") boolean enabled
    ) {
        return new RateLimitFilter(redisTemplateProvider, jsonMapper, enabled);
    }

    @Bean
    @Order(2)
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JsonMapper jsonMapper,
            RateLimitFilter rateLimitFilter,
            @Value("${springdoc.swagger-ui.enabled:false}") boolean swaggerEnabled
    ) throws Exception {
        AuthenticationEntryPoint entryPoint = authenticationEntryPoint(jsonMapper);
        AccessDeniedHandler deniedHandler = accessDeniedHandler(jsonMapper);

        return http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000))
                )
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/users/register").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/tours/mine").authenticated();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/tours", "/api/v1/tours/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/media/tours/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/places").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/robots.txt", "/sitemap.xml", "/share/tour/**").permitAll();
                    if (swaggerEnabled) {
                        auth.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler)
                )
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                )
                .build();
    }

    /**
     * Dice qué páginas web pueden llamar a esta API desde un navegador. Los orígenes se configuran en
     * globalest.security.cors.allowed-origin-patterns para no dejarlos fijos en el código.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${globalest.security.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}")
            List<String> allowedOriginPatterns
    ) {
        if (allowedOriginPatterns.stream().anyMatch(pattern -> pattern != null && pattern.strip().equals("*"))) {
            throw new IllegalStateException(
                    "CORS_ALLOWED_ORIGINS no puede contener '*' cuando allowCredentials está activo."
            );
        }
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(allowedOriginPatterns);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of(
                "Authorization", "Content-Type", "Idempotency-Key", "X-Globalest-Client", "Accept-Language"
        ));
        config.setExposedHeaders(List.of("Location"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /**
     * Respuesta cuando no has iniciado sesión: 401.
     */
    // authenticationEntryPoint, se nutre de JsonMapper y HttpServletRequest para enviar (AuthenticationEntryPoint) a -> SecurityConfig.securityFilterChain
    private AuthenticationEntryPoint authenticationEntryPoint(JsonMapper jsonMapper) {
        return (request, response, authException) -> ProblemDetailWriter.write(
                response,
                jsonMapper,
                HttpStatus.UNAUTHORIZED,
                "Unauthorized",
                "Autenticación requerida.",
                request.getRequestURI(),
                "UNAUTHORIZED"
        );
    }

    /**
     * Respuesta cuando has iniciado sesión pero no tienes permiso: 403.
     */
    // accessDeniedHandler, se nutre de JsonMapper y HttpServletRequest para enviar (AccessDeniedHandler) a -> SecurityConfig.securityFilterChain
    private AccessDeniedHandler accessDeniedHandler(JsonMapper jsonMapper) {
        return (request, response, accessDeniedException) -> ProblemDetailWriter.write(
                response,
                jsonMapper,
                HttpStatus.FORBIDDEN,
                "Forbidden",
                "No tienes permisos para acceder a este recurso.",
                request.getRequestURI(),
                "ACCESS_DENIED"
        );
    }

    /**
     * Lee el rol que viene dentro del JWT y se lo pasa a Spring como "ROLE_COMPANY" o "ROLE_TRAVELER".
     */
    // jwtAuthenticationConverter, se nutre de Jwt (claim role) y SimpleGrantedAuthority para enviar (JwtAuthenticationConverter) a -> SecurityConfig.securityFilterChain
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String role = jwt.getClaimAsString("role");
            if (role == null || role.isBlank()) {
                return List.of();
            }
            return List.of(new SimpleGrantedAuthority("ROLE_" + role));
        });
        return converter;
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no está disponible en la JVM.", ex);
        }
    }
}
