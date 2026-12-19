package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.user.domain.model.AuthTokens;
import com.sebas.globalest.user.domain.port.in.LoginUseCase;
import com.sebas.globalest.user.domain.port.in.LogoutUseCase;
import com.sebas.globalest.user.domain.port.in.RefreshTokenUseCase;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.AuthTokensResponseDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.LoginRequestDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.RefreshTokenRequestDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Qué es: el controlador de la sesión (/api/v1/auth).
 *
 * <p>Para qué sirve: ofrece tres acciones: entrar (login), renovar (refresh) y salir (logout).
 *
 * <p>Por dentro: cada método pasa los datos a su caso de uso y convierte el resultado en una respuesta
 * HTTP.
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
    public ResponseEntity<AuthTokensResponseDto> login(@Valid @RequestBody LoginRequestDto request) {
        AuthTokens tokens = loginUseCase.login(request.toCommand());
        return ResponseEntity.ok(AuthTokensResponseDto.from(tokens));
    }

    // refresh, se nutre de RefreshTokenRequestDto, RefreshTokenUseCase y AuthTokensResponseDto para enviar (ResponseEntity<AuthTokensResponseDto>) a -> Clientes HTTP / Frontend (POST /api/v1/auth/refresh)
    @PostMapping("/refresh")
    public ResponseEntity<AuthTokensResponseDto> refresh(@Valid @RequestBody RefreshTokenRequestDto request) {
        AuthTokens tokens = refreshTokenUseCase.refresh(request.refreshToken());
        return ResponseEntity.ok(AuthTokensResponseDto.from(tokens));
    }

    // logout, se nutre de RefreshTokenRequestDto y LogoutUseCase para enviar (ResponseEntity<Void>) a -> Clientes HTTP / Frontend (POST /api/v1/auth/logout)
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequestDto request) {
        logoutUseCase.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }
}
