package com.sebas.globalest.shared.infrastructure.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RateLimitFilterTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("Debe responder 429 ProblemDetail con Retry-After cuando se supera el límite en login")
    void shouldReturn429WhenLoginLimitExceeded() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redis);
        when(redis.execute(any(RedisScript.class), anyList(), anyString()))
                .thenReturn(List.of(11L, 45_000L));

        RateLimitFilter filter = new RateLimitFilter(provider, jsonMapper, true);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr("198.51.100.10");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("45");
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString()).contains("RATE_LIMIT_EXCEEDED");
    }

    @Test
    @DisplayName("Debe dejar pasar la petición cuando está dentro del límite")
    void shouldAllowRequestWithinLimit() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redis);
        when(redis.execute(any(RedisScript.class), anyList(), anyString()))
                .thenReturn(List.of(1L, 60_000L));

        RateLimitFilter filter = new RateLimitFilter(provider, jsonMapper, true);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/users/register");
        request.setRemoteAddr("198.51.100.11");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
    }

    @Test
    @DisplayName("Debe ignorar rutas no limitadas sin consultar Redis")
    void shouldSkipNonRateLimitedPaths() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redis);

        RateLimitFilter filter = new RateLimitFilter(provider, jsonMapper, true);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/tours");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(redis, never()).execute(any(RedisScript.class), anyList(), any());
    }

    @Test
    @DisplayName("Debe dejar pasar en modo fail-open si Redis lanza error transitorio")
    void shouldFailOpenWhenRedisThrows() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redis);
        when(redis.execute(any(RedisScript.class), anyList(), anyString()))
                .thenThrow(new RuntimeException("Redis connection refused"));

        RateLimitFilter filter = new RateLimitFilter(provider, jsonMapper, true);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr("198.51.100.12");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("No debe consultar Redis cuando el filtro está desactivado")
    void shouldSkipWhenDisabled() throws Exception {
        @SuppressWarnings("unchecked")
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        RateLimitFilter filter = new RateLimitFilter(provider, jsonMapper, false);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(provider, never()).getIfAvailable();
    }

    @Test
    @DisplayName("El asistente admite cinco consultas por minuto y rechaza la sexta")
    void shouldLimitAssistant() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redis);
        when(redis.execute(any(RedisScript.class), anyList(), anyString()))
                .thenReturn(List.of(5L, 45_000L), List.of(6L, 45_000L));
        RateLimitFilter filter = new RateLimitFilter(provider, jsonMapper, true);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/assistant/recommendations");
        MockHttpServletResponse fifth = new MockHttpServletResponse();
        MockHttpServletResponse sixth = new MockHttpServletResponse();

        filter.doFilter(request, fifth, mock(FilterChain.class));
        filter.doFilter(new MockHttpServletRequest("POST", "/api/v1/assistant/recommendations"), sixth, mock(FilterChain.class));

        assertThat(fifth.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(sixth.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
    }
}
