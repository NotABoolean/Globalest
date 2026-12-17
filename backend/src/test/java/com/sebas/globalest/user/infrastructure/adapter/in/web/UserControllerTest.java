package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import com.sebas.globalest.user.domain.exception.DuplicateEmailException;
import com.sebas.globalest.user.domain.exception.DuplicateUsernameException;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.RegisterUserUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, ProblemDetailExceptionHandler.class})
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RegisterUserUseCase registerUserUseCase;

    @Test
    @DisplayName("POST /api/v1/users/register con datos válidos debe devolver 201 Created sin exponer passwordHash")
    void shouldRegisterUserAndReturn201WithoutPasswordHash() throws Exception {
        UUID id = UuidV7.generate();
        Instant createdOn = Instant.parse("2026-12-17T10:00:00Z");
        User registeredUser = new User(
                id,
                "sebas_travel",
                "Sebastián",
                "Tovar",
                "García",
                new Email("sebas@globalest.com"),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$secret"),
                Role.TRAVELER,
                null,
                createdOn,
                createdOn
        );

        when(registerUserUseCase.register(any())).thenReturn(registeredUser);

        String requestBody = """
                {
                  "username": "sebas_travel",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "secondLastName": "García",
                  "email": "Sebas@Globalest.com",
                  "password": "Globalest2026!",
                  "role": "TRAVELER"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.username").value("sebas_travel"))
                .andExpect(jsonPath("$.email").value("sebas@globalest.com"))
                .andExpect(jsonPath("$.role").value("TRAVELER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/v1/users/register con email duplicado debe devolver 409 ProblemDetail")
    void shouldReturn409WhenEmailIsDuplicated() throws Exception {
        when(registerUserUseCase.register(any()))
                .thenThrow(new DuplicateEmailException("Ya existe un usuario registrado con el correo: sebas@globalest.com"));

        String requestBody = """
                {
                  "username": "sebas_travel",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "email": "sebas@globalest.com",
                  "password": "Globalest2026!",
                  "role": "TRAVELER"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_EMAIL"));
    }

    @Test
    @DisplayName("POST /api/v1/users/register con username duplicado debe devolver 409 ProblemDetail")
    void shouldReturn409WhenUsernameIsDuplicated() throws Exception {
        when(registerUserUseCase.register(any()))
                .thenThrow(new DuplicateUsernameException("Ya existe un usuario registrado con el nombre de usuario: sebas_travel"));

        String requestBody = """
                {
                  "username": "sebas_travel",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "email": "sebas@globalest.com",
                  "password": "Globalest2026!",
                  "role": "TRAVELER"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_USERNAME"));
    }

    @Test
    @DisplayName("POST /api/v1/users/register con body inválido debe devolver 400 VALIDATION_ERROR con violations")
    void shouldReturn400WhenRequestBodyIsInvalid() throws Exception {
        String invalidBody = """
                {
                  "username": "   ",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "email": "correo-invalido",
                  "password": "123",
                  "role": null
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.violations").isArray())
                .andExpect(jsonPath("$.violations", not(empty())));

        verifyNoInteractions(registerUserUseCase);
    }

    @Test
    @DisplayName("Petición sin autenticar a ruta protegida debe devolver 401 UNAUTHORIZED en ProblemDetail")
    void shouldReturn401WhenAccessingProtectedEndpointUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("POST /api/v1/users/register con JSON malformado debe devolver 400 ProblemDetail")
    void shouldReturn400ProblemDetailOnMalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        verifyNoInteractions(registerUserUseCase);
    }

    @Test
    @DisplayName("POST /api/v1/users/register con rol enum inválido debe devolver 400 ProblemDetail")
    void shouldReturn400ProblemDetailOnInvalidEnumRole() throws Exception {
        String requestBody = """
                {
                  "username": "sebas_travel",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "email": "sebas@globalest.com",
                  "password": "Globalest2026!",
                  "role": "SUPERADMIN"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        verifyNoInteractions(registerUserUseCase);
    }

    @Test
    @DisplayName("GET /api/v1/users/register autenticado debe devolver 405 ProblemDetail")
    void shouldReturn405ProblemDetailOnUnsupportedHttpMethod() throws Exception {
        mockMvc.perform(get("/api/v1/users/register").with(user("tester")))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("IllegalArgumentException de dominio debe devolver 400 INVALID_ARGUMENT en ProblemDetail")
    void shouldReturn400ProblemDetailOnDomainIllegalArgument() throws Exception {
        when(registerUserUseCase.register(any()))
                .thenThrow(new IllegalArgumentException("Regla de dominio incumplida"));

        String requestBody = """
                {
                  "username": "sebas_travel",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "email": "sebas@globalest.com",
                  "password": "Globalest2026!",
                  "role": "TRAVELER"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INVALID_ARGUMENT"));
    }

    @Test
    @DisplayName("Excepción no controlada debe devolver 500 genérico sin filtrar detalles internos")
    void shouldReturn500GenericProblemDetailWithoutLeakingInternalMessage() throws Exception {
        when(registerUserUseCase.register(any()))
                .thenThrow(new RuntimeException("SENSITIVE_DB_PASSWORD_LEAK"));

        String requestBody = """
                {
                  "username": "sebas_travel",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "email": "sebas@globalest.com",
                  "password": "Globalest2026!",
                  "role": "TRAVELER"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_SERVER_ERROR"))
                .andExpect(content().string(not(containsString("SENSITIVE_DB_PASSWORD_LEAK"))));
    }

    @Test
    @DisplayName("AccessDeniedException en capa de aplicación debe devolver 403 ACCESS_DENIED en ProblemDetail")
    void shouldReturn403ProblemDetailOnAccessDenied() throws Exception {
        when(registerUserUseCase.register(any()))
                .thenThrow(new AccessDeniedException("Denied"));

        String requestBody = """
                {
                  "username": "sebas_travel",
                  "firstName": "Sebastián",
                  "lastName": "Tovar",
                  "email": "sebas@globalest.com",
                  "password": "Globalest2026!",
                  "role": "TRAVELER"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
    }
}
