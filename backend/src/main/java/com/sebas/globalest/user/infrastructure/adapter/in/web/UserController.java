package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.media.infrastructure.adapter.in.web.UploadedPhoto;
import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.ChangePasswordUseCase;
import com.sebas.globalest.user.domain.port.in.DeleteAccountUseCase;
import com.sebas.globalest.user.domain.port.in.GetUserProfileUseCase;
import com.sebas.globalest.user.domain.port.in.ProfilePhotoUseCase;
import com.sebas.globalest.user.domain.port.in.RegisterUserUseCase;
import com.sebas.globalest.user.domain.port.in.UpdateProfileUseCase;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.ChangePasswordRequestDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.DeleteAccountRequestDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.RegisterUserRequestDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.UpdateProfileRequestDto;
import com.sebas.globalest.user.infrastructure.adapter.in.web.dto.UserResponseDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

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
    private final UpdateProfileUseCase updateProfileUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;
    private final ProfilePhotoUseCase profilePhotoUseCase;
    private final DeleteAccountUseCase deleteAccountUseCase;

    public UserController(
            RegisterUserUseCase registerUserUseCase,
            GetUserProfileUseCase getUserProfileUseCase,
            UpdateProfileUseCase updateProfileUseCase,
            ChangePasswordUseCase changePasswordUseCase,
            ProfilePhotoUseCase profilePhotoUseCase,
            DeleteAccountUseCase deleteAccountUseCase
    ) {
        this.registerUserUseCase = registerUserUseCase;
        this.getUserProfileUseCase = getUserProfileUseCase;
        this.updateProfileUseCase = updateProfileUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
        this.profilePhotoUseCase = profilePhotoUseCase;
        this.deleteAccountUseCase = deleteAccountUseCase;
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
        User user = getUserProfileUseCase.getById(extractUserId(jwt));
        return ResponseEntity.ok(UserResponseDto.from(user));
    }

    /**
     * Cambia los datos de quien hace la petición. Si cambia el correo, exige la contraseña actual.
     */
    // updateMe, se nutre de Jwt, UpdateProfileRequestDto y UpdateProfileUseCase para enviar (UserResponseDto) a -> Clientes HTTP / Frontend (PUT /api/v1/users/me)
    @PutMapping("/me")
    public UserResponseDto updateMe(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequestDto request
    ) {
        return UserResponseDto.from(updateProfileUseCase.update(request.toCommand(extractUserId(jwt))));
    }

    /**
     * Cambia la contraseña y cierra todas las sesiones, también la de quien lo pide: tiene que volver a
     * entrar con la nueva.
     */
    // changePassword, se nutre de Jwt, ChangePasswordRequestDto y ChangePasswordUseCase para enviar (ResponseEntity<Void>) a -> Clientes HTTP / Frontend (PUT /api/v1/users/me/password)
    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequestDto request
    ) {
        changePasswordUseCase.change(
                extractUserId(jwt), request.currentPassword(), new Password(request.newPassword())
        );
        return ResponseEntity.noContent().build();
    }

    /**
     * Pone o cambia la foto de perfil. La anterior se borra.
     */
    // changePhoto, se nutre de Jwt, MultipartFile y ProfilePhotoUseCase para enviar (UserResponseDto) a -> Clientes HTTP / Frontend (POST /api/v1/users/me/photo)
    @PostMapping(path = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserResponseDto changePhoto(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "file", required = false) MultipartFile file
    ) {
        return UserResponseDto.from(profilePhotoUseCase.change(extractUserId(jwt), new UploadedPhoto(file)));
    }

    // removePhoto, se nutre de Jwt y ProfilePhotoUseCase para enviar (UserResponseDto) a -> Clientes HTTP / Frontend (DELETE /api/v1/users/me/photo)
    @DeleteMapping("/me/photo")
    public UserResponseDto removePhoto(@AuthenticationPrincipal Jwt jwt) {
        return UserResponseDto.from(profilePhotoUseCase.remove(extractUserId(jwt)));
    }

    /**
     * Elimina la cuenta de quien hace la petición. Es un POST y no un DELETE porque lleva la contraseña en
     * los datos, y HTTP no garantiza que los de un DELETE lleguen.
     */
    // deleteMe, se nutre de Jwt, DeleteAccountRequestDto y DeleteAccountUseCase para enviar (ResponseEntity<Void>) a -> Clientes HTTP / Frontend (POST /api/v1/users/me/delete)
    @PostMapping("/me/delete")
    public ResponseEntity<Void> deleteMe(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody DeleteAccountRequestDto request
    ) {
        deleteAccountUseCase.delete(extractUserId(jwt), request.currentPassword());
        return ResponseEntity.noContent().build();
    }

    /**
     * Saca el id del usuario del JWT. Si falta o no es válido, responde 401.
     */
    private static UUID extractUserId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new InvalidCredentialsException();
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException _) {
            throw new InvalidCredentialsException();
        }
    }
}
