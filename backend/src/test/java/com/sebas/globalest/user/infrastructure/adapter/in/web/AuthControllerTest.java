package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import com.sebas.globalest.user.domain.exception.InvalidRefreshTokenException;
import com.sebas.globalest.user.domain.model.AuthTokens;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.port.in.LoginCommand;
import com.sebas.globalest.user.domain.port.in.LoginUseCase;
import com.sebas.globalest.user.domain.port.in.LogoutUseCase;
import com.sebas.globalest.user.domain.port.in.RefreshTokenUseCase;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtCodecConfig.class, ProblemDetailExceptionHandler.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LoginUseCase loginUseCase;

    @MockitoBean
    private RefreshTokenUseCase refreshTokenUseCase;

    @MockitoBean
    private LogoutUseCase logoutUseCase;

    @Test
    @DisplayName("POST /api/v1/auth/login válido debe devolver 200 OK con Bearer tokens")
    void shouldLoginAndReturn200WithTokens() throws Exception {
        var accessExpires = Instant.parse("2026-12-17T12:15:00Z");
        var refreshExpires = Instant.parse("2026-12-24T12:00:00Z");
        var tokens = new AuthTokens(
                new IssuedToken("jwt-access-token", accessExpires),
                new IssuedToken("opaque-refresh-token", refreshExpires)
        );
        when(loginUseCase.login(any())).thenReturn(tokens);

        String body = """
                {
                  "email": "Sebas@Globalest.com",
                  "password": "gato-negro-2026!"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").value("jwt-access-token"))
                .andExpect(jsonPath("$.refreshToken").value("opaque-refresh-token"))
                .andExpect(jsonPath("$.accessTokenExpiresAt").value("2026-12-17T12:15:00Z"))
                .andExpect(jsonPath("$.refreshTokenExpiresAt").value("2026-12-24T12:00:00Z"));

        verify(loginUseCase).login(new LoginCommand("Sebas@Globalest.com", "gato-negro-2026!"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login con identifier de username debe devolver 200 OK")
    void shouldLoginWithUsernameIdentifierAndReturn200WithTokens() throws Exception {
        var accessExpires = Instant.parse("2026-12-17T12:15:00Z");
        var refreshExpires = Instant.parse("2026-12-24T12:00:00Z");
        var tokens = new AuthTokens(
                new IssuedToken("jwt-access-token", accessExpires),
                new IssuedToken("opaque-refresh-token", refreshExpires)
        );
        when(loginUseCase.login(any())).thenReturn(tokens);

        String body = """
                {
                  "identifier": "sebas_travel",
                  "password": "gato-negro-2026!"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").value("jwt-access-token"));

        verify(loginUseCase).login(new LoginCommand("sebas_travel", "gato-negro-2026!"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login con credenciales inválidas debe devolver 401 INVALID_CREDENTIALS")
    void shouldReturn401WhenCredentialsAreInvalid() throws Exception {
        when(loginUseCase.login(any())).thenThrow(new InvalidCredentialsException());

        String body = """
                {
                  "email": "sebas@globalest.com",
                  "password": "WrongPassword!"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login con body inválido debe devolver 400 VALIDATION_ERROR")
    void shouldReturn400WhenLoginBodyIsInvalid() throws Exception {
        String invalidBody = """
                {
                  "identifier": "   ",
                  "password": "   "
                }
                """;

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        verifyNoInteractions(loginUseCase);
    }

    @Test
    @DisplayName("POST /api/v1/auth/refresh válido debe devolver 200 OK con tokens rotados")
    void shouldRefreshTokensAndReturn200() throws Exception {
        var accessExpires = Instant.parse("2026-12-17T12:30:00Z");
        var refreshExpires = Instant.parse("2026-12-24T12:15:00Z");
        var rotated = new AuthTokens(
                new IssuedToken("rotated-jwt", accessExpires),
                new IssuedToken("rotated-refresh", refreshExpires)
        );
        when(refreshTokenUseCase.refresh("valid-refresh-token")).thenReturn(rotated);

        String body = """
                {
                  "refreshToken": "valid-refresh-token"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").value("rotated-jwt"))
                .andExpect(jsonPath("$.refreshToken").value("rotated-refresh"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/refresh con token inválido debe devolver 401 INVALID_REFRESH_TOKEN")
    void shouldReturn401WhenRefreshTokenIsInvalid() throws Exception {
        when(refreshTokenUseCase.refresh("expired-token")).thenThrow(new InvalidRefreshTokenException());

        String body = """
                {
                  "refreshToken": "expired-token"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/logout válido debe devolver 204 No Content")
    void shouldLogoutAndReturn204() throws Exception {
        String body = """
                {
                  "refreshToken": "valid-refresh-token"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNoContent());

        verify(logoutUseCase).logout("valid-refresh-token");
    }

    @Test
    @DisplayName("La web recibe el refresh token en una cookie HttpOnly y nunca en el JSON")
    void shouldGiveWebClientsTheRefreshTokenOnlyInAnHttpOnlyCookie() throws Exception {
        when(loginUseCase.login(any())).thenReturn(new AuthTokens(
                new IssuedToken("jwt-access-token", Instant.now().plusSeconds(900)),
                new IssuedToken("opaque-refresh-token", Instant.now().plusSeconds(3600))
        ));

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Globalest-Client", "web")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"sebas\",\"password\":\"gato-negro-2026!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-access-token"))
                .andExpect(content().string(not(containsString("opaque-refresh-token"))))
                .andExpect(cookie().value("globalest_refresh", "opaque-refresh-token"))
                .andExpect(cookie().httpOnly("globalest_refresh", true))
                .andExpect(cookie().sameSite("globalest_refresh", "Strict"))
                .andExpect(cookie().path("globalest_refresh", "/api/v1/auth"));
    }

    @Test
    @DisplayName("La cookie no sirve sin la cabecera de nuestra web: así se evita el CSRF")
    void shouldIgnoreCookieWithoutClientHeader() throws Exception {
        when(refreshTokenUseCase.refresh(null)).thenThrow(new InvalidRefreshTokenException());

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("globalest_refresh", "stolen-ride")))
                .andExpect(status().isUnauthorized());

        verify(refreshTokenUseCase, never()).refresh("stolen-ride");
    }

    @Test
    @DisplayName("Salir en la web anula el token de la cookie y la borra, aunque ya no hubiera cookie")
    void shouldRevokeAndDeleteCookieOnWebLogout() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("X-Globalest-Client", "web")
                        .cookie(new Cookie("globalest_refresh", "web-token")))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("globalest_refresh", 0));
        verify(logoutUseCase).logout("web-token");

        mockMvc.perform(post("/api/v1/auth/logout").header("X-Globalest-Client", "web"))
                .andExpect(status().isNoContent());
        verifyNoMoreInteractions(logoutUseCase);
    }

    @Test
    @DisplayName("Otra web no puede enviar la cabecera X-Globalest-Client: CORS lo rechaza")
    void shouldRejectPreflightFromForeignOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/auth/refresh")
                        .header("Origin", "https://malo.example")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "x-globalest-client"))
                .andExpect(status().isForbidden());
        mockMvc.perform(options("/api/v1/auth/refresh")
                        .header("Origin", "http://localhost:8081")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "x-globalest-client"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/v1/auth/refresh cuando Redis cae debe devolver 503 SERVICE_UNAVAILABLE sin filtrar IP interna")
    void shouldReturn503WithoutLeakingInternalHostWhenRedisFails() throws Exception {
        when(refreshTokenUseCase.refresh("any-token"))
                .thenThrow(new RedisConnectionFailureException("Unable to connect to 10.0.0.55:6379"));

        String body = """
                {
                  "refreshToken": "any-token"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("SERVICE_UNAVAILABLE"))
                .andExpect(content().string(not(containsString("10.0.0.55"))));
    }
}
