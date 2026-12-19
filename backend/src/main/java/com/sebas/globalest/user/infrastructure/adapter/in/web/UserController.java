package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.GetUserProfileUseCase;
import com.sebas.globalest.user.domain.port.in.RegisterUserUseCase;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.RegisterUserRequestDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.UserResponseDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Qué es: el controlador que atiende las peticiones sobre usuarios (/api/v1/users).
 *
 * <p>Para qué sirve: traduce entre HTTP y el resto del programa: recibe JSON, llama al caso de uso y
 * devuelve JSON.
 *
 * <p>Por dentro: no contiene reglas de negocio. Tampoco captura errores: de eso se encarga
 * ProblemDetailExceptionHandler.
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final RegisterUserUseCase registerUserUseCase;
    private final GetUserProfileUseCase getUserProfileUseCase;

    public UserController(
            RegisterUserUseCase registerUserUseCase,
            GetUserProfileUseCase getUserProfileUseCase
    ) {
        this.registerUserUseCase = registerUserUseCase;
        this.getUserProfileUseCase = getUserProfileUseCase;
    }

    /**
     * Registra una cuenta y responde 201. @Valid revisa el formato antes de entrar aquí; si algo
     * falla, el cliente recibe un 400.
     */
    // register, se nutre de RegisterUserRequestDto, RegisterUserUseCase y UserResponseDto para enviar (ResponseEntity<UserResponseDto>) a -> Clientes HTTP / Frontend (POST /api/v1/users/register)
    @PostMapping("/register")
    public ResponseEntity<UserResponseDto> register(@Valid @RequestBody RegisterUserRequestDto request) {
        User registered = registerUserUseCase.register(request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponseDto.from(registered));
    }

    /**
     * Devuelve los datos del usuario que hace la petición. Su id sale del JWT, que va firmado, y no de
     * la URL: así nadie puede pedir el perfil de otra persona.
     */
    // me, se nutre de Jwt (@AuthenticationPrincipal), GetUserProfileUseCase y UserResponseDto para enviar (ResponseEntity<UserResponseDto>) a -> Clientes HTTP / Frontend (GET /api/v1/users/me)
    @GetMapping("/me")
    public ResponseEntity<UserResponseDto> me(@AuthenticationPrincipal Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new InvalidCredentialsException();
        }
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException _) {
            throw new InvalidCredentialsException();
        }
        User user = getUserProfileUseCase.getById(userId);
        return ResponseEntity.ok(UserResponseDto.from(user));
    }
}
