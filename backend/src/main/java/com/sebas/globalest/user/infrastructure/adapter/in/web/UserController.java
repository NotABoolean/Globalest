package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.RegisterUserUseCase;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.RegisterUserRequestDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.UserResponseDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final RegisterUserUseCase registerUserUseCase;

    public UserController(RegisterUserUseCase registerUserUseCase) {
        this.registerUserUseCase = registerUserUseCase;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponseDto> register(@Valid @RequestBody RegisterUserRequestDto request) {
        User registered = registerUserUseCase.register(request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponseDto.from(registered));
    }
}
