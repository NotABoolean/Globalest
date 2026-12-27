package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.user.domain.model.AuthTokens;
import com.sebas.globalest.user.domain.port.in.LoginUseCase;
import com.sebas.globalest.user.domain.port.in.LogoutUseCase;
import com.sebas.globalest.user.domain.port.in.RefreshTokenUseCase;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.AuthTokensResponseDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.LoginRequestDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.RefreshTokenRequestDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Qué es: el controlador de la sesión (/api/v1/auth).
 *
 * <p>Para qué sirve: ofrece tres acciones: entrar (login), renovar (refresh) y salir (logout).
 *
 * <p>Por dentro: cada método pasa los datos a su caso de uso y convierte el resultado en una respuesta
 * HTTP. El refresh token viaja de dos maneras: la web lo lleva en una cookie (ver RefreshTokenCookie) y
 * los móviles, en el JSON.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final LoginUseCase loginUseCase;
    private final RefreshTokenUseCase refreshTokenUseCase;
    private final LogoutUseCase logoutUseCase;

    public AuthController(
            LoginUseCase loginUseCase,
            RefreshTokenUseCase refreshTokenUseCase,
            LogoutUseCase logoutUseCase
    ) {
        this.loginUseCase = loginUseCase;
        this.refreshTokenUseCase = refreshTokenUseCase;
        this.logoutUseCase = logoutUseCase;
    }

    // login, se nutre de LoginRequestDto, LoginUseCase y AuthTokensResponseDto para enviar (ResponseEntity<AuthTokensResponseDto>) a -> Clientes HTTP / Frontend (POST /api/v1/auth/login)
    @PostMapping("/login")
    public ResponseEntity<AuthTokensResponseDto> login(
            @Valid @RequestBody LoginRequestDto request,
            @RequestHeader(name = RefreshTokenCookie.CLIENT_HEADER, required = false) String client,
            HttpServletRequest httpRequest
    ) {
        return respond(loginUseCase.login(request.toCommand()), client, httpRequest);
    }

    // refresh, se nutre de RefreshTokenRequestDto, RefreshTokenUseCase y AuthTokensResponseDto para enviar (ResponseEntity<AuthTokensResponseDto>) a -> Clientes HTTP / Frontend (POST /api/v1/auth/refresh)
    @PostMapping("/refresh")
    public ResponseEntity<AuthTokensResponseDto> refresh(
            @Valid @RequestBody(required = false) RefreshTokenRequestDto request,
            @RequestHeader(name = RefreshTokenCookie.CLIENT_HEADER, required = false) String client,
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String cookie,
            HttpServletRequest httpRequest
    ) {
        return respond(refreshTokenUseCase.refresh(pickToken(request, client, cookie)), client, httpRequest);
    }

    // logout, se nutre de RefreshTokenRequestDto y LogoutUseCase para enviar (ResponseEntity<Void>) a -> Clientes HTTP / Frontend (POST /api/v1/auth/logout)
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody(required = false) RefreshTokenRequestDto request,
            @RequestHeader(name = RefreshTokenCookie.CLIENT_HEADER, required = false) String client,
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String cookie,
            HttpServletRequest httpRequest
    ) {
        String token = pickToken(request, client, cookie);
        if (!RefreshTokenCookie.isWeb(client)) {
            logoutUseCase.logout(token);
            return ResponseEntity.noContent().build();
        }
        // Si la cookie ya había caducado no hay nada que anular, pero salir tiene que funcionar igual.
        if (token != null && !token.isBlank()) {
            logoutUseCase.logout(token);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, RefreshTokenCookie.deleted(httpRequest.isSecure()).toString())
                .build();
    }

    /**
     * La cookie solo se tiene en cuenta si la petición viene de nuestra web.
     */
    private static String pickToken(RefreshTokenRequestDto request, String client, String cookie) {
        if (RefreshTokenCookie.isWeb(client)) {
            return cookie;
        }
        return request == null ? null : request.refreshToken();
    }

    /**
     * A la web le pone el refresh token en la cookie y no lo escribe en el JSON; a los móviles se lo
     * entrega en el JSON.
     */
    private static ResponseEntity<AuthTokensResponseDto> respond(
            AuthTokens tokens,
            String client,
            HttpServletRequest httpRequest
    ) {
        if (!RefreshTokenCookie.isWeb(client)) {
            return ResponseEntity.ok(AuthTokensResponseDto.from(tokens));
        }
        var cookie = RefreshTokenCookie.holding(tokens.refreshToken(), httpRequest.isSecure());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(AuthTokensResponseDto.withoutRefreshToken(tokens));
    }
}
