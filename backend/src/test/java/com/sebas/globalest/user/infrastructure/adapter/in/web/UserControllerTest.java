package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import com.sebas.globalest.user.domain.exception.DuplicateCompanyNameException;
import com.sebas.globalest.user.domain.exception.DuplicateEmailException;
import com.sebas.globalest.user.domain.exception.DuplicateUsernameException;
import com.sebas.globalest.user.domain.exception.WrongPasswordException;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.model.UserTestDataBuilder;
import com.sebas.globalest.user.domain.port.in.ChangePasswordUseCase;
import com.sebas.globalest.user.domain.port.in.DeleteAccountUseCase;
import com.sebas.globalest.user.domain.port.in.GetUserProfileUseCase;
import com.sebas.globalest.user.domain.port.in.ProfilePhotoUseCase;
import com.sebas.globalest.user.domain.port.in.RegisterUserUseCase;
import com.sebas.globalest.user.domain.port.in.UpdateProfileUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, JwtCodecConfig.class, ProblemDetailExceptionHandler.class})
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @MockitoBean
    private RegisterUserUseCase registerUserUseCase;

    @MockitoBean
    private GetUserProfileUseCase getUserProfileUseCase;

    @MockitoBean
    private UpdateProfileUseCase updateProfileUseCase;

    @MockitoBean
    private ChangePasswordUseCase changePasswordUseCase;

    @MockitoBean
    private ProfilePhotoUseCase profilePhotoUseCase;

    @MockitoBean
    private DeleteAccountUseCase deleteAccountUseCase;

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
                  "password": "gato-negro-2026!",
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
    @DisplayName("POST /api/v1/users/register COMPANY debe propagar companyName al caso de uso y devolverlo en la respuesta")
    void shouldRegisterCompanyPropagatingCompanyName() throws Exception {
        UUID id = UuidV7.generate();
        Instant createdOn = Instant.parse("2026-12-17T10:00:00Z");
        User registeredCompany = new User(
                id,
                "explora_madrid",
                "Explora",
                "Madrid",
                null,
                new Email("hola@exploramadrid.es"),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$secret"),
                Role.COMPANY,
                "Explora Madrid S.L.",
                null,
                createdOn,
                createdOn
        );

        when(registerUserUseCase.register(any())).thenReturn(registeredCompany);

        String requestBody = """
                {
                  "username": "explora_madrid",
                  "firstName": "Explora",
                  "lastName": "Madrid",
                  "email": "hola@exploramadrid.es",
                  "password": "gato-negro-2026!",
                  "role": "COMPANY",
                  "companyName": "Explora Madrid S.L."
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("COMPANY"))
                .andExpect(jsonPath("$.companyName").value("explora madrid s.l."));

        verify(registerUserUseCase).register(argThat(command ->
                command.role() == Role.COMPANY && "Explora Madrid S.L.".equals(command.companyName())));
    }

    @Test
    @DisplayName("POST /api/v1/users/register con nombre de empresa ya usado debe devolver 409 DUPLICATE_COMPANY_NAME")
    void shouldReturn409WhenCompanyNameIsDuplicated() throws Exception {
        when(registerUserUseCase.register(any()))
                .thenThrow(new DuplicateCompanyNameException("Ya existe una empresa registrada con el nombre: llama"));

        String requestBody = """
                {
                  "username": "llama_tours",
                  "firstName": "Llama",
                  "lastName": "Tours",
                  "email": "hola@llama.pe",
                  "password": "gato-negro-2026!",
                  "role": "COMPANY",
                  "companyName": "Llama"
                }
                """;

        mockMvc.perform(post("/api/v1/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_COMPANY_NAME"));
    }

    @Test
    @DisplayName("POST /api/v1/users/register COMPANY sin companyName debe devolver 400 INVALID_ARGUMENT")
    void shouldReturn400WhenCompanyHasNoCompanyName() throws Exception {
        when(registerUserUseCase.register(any()))
                .thenThrow(new IllegalArgumentException("El nombre de la empresa es obligatorio para cuentas de tipo COMPANY."));

        String requestBody = """
                {
                  "username": "explora_madrid",
                  "firstName": "Explora",
                  "lastName": "Madrid",
                  "email": "hola@exploramadrid.es",
                  "password": "gato-negro-2026!",
                  "role": "COMPANY"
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
                  "password": "gato-negro-2026!",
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
                  "password": "gato-negro-2026!",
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
                  "password": "gato-negro-2026!",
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
                  "password": "gato-negro-2026!",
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
                  "password": "gato-negro-2026!",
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
                  "password": "gato-negro-2026!",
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

    @Test
    @DisplayName("GET /api/v1/users/me con Bearer JWT válido debe devolver 200 OK con el perfil del usuario")
    void shouldReturnAuthenticatedUserProfileWithValidBearerJwt() throws Exception {
        UUID id = UuidV7.generate();
        Instant createdOn = Instant.parse("2026-12-17T10:00:00Z");
        User user = new User(
                id,
                "sebas_travel",
                "Sebastián",
                "Tovar",
                "García",
                new Email("sebas@globalest.com"),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$secret"),
                Role.TRAVELER,
                null,
                null,
                createdOn,
                createdOn
        );

        when(getUserProfileUseCase.getById(id)).thenReturn(user);

        Instant now = Instant.now();
        String token = encodeJwt(id, user, now, now.plus(Duration.ofMinutes(15)));

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.username").value("sebas_travel"))
                .andExpect(jsonPath("$.email").value("sebas@globalest.com"))
                .andExpect(jsonPath("$.role").value("TRAVELER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/v1/users/me con Bearer JWT alterado o malformado debe devolver 401 UNAUTHORIZED")
    void shouldReturn401WhenBearerJwtIsMalformedOrTampered() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        verifyNoInteractions(getUserProfileUseCase);
    }

    @Test
    @DisplayName("GET /api/v1/users/me con Bearer JWT expirado debe devolver 401 UNAUTHORIZED")
    void shouldReturn401WhenBearerJwtIsExpired() throws Exception {
        UUID id = UuidV7.generate();
        Instant createdOn = Instant.parse("2026-12-17T10:00:00Z");
        User user = new User(
                id,
                "sebas_travel",
                "Sebastián",
                "Tovar",
                null,
                new Email("sebas@globalest.com"),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$secret"),
                Role.TRAVELER,
                null,
                null,
                createdOn,
                createdOn
        );

        Instant now = Instant.now();
        String expiredToken = encodeJwt(id, user, now.minus(Duration.ofMinutes(30)), now.minus(Duration.ofMinutes(15)));

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        verifyNoInteractions(getUserProfileUseCase);
    }

    private static final String PROFILE_BODY = """
            {
              "username": "sebas_travel",
              "firstName": "Sebastián",
              "lastName": "Tovar",
              "email": "nuevo@globalest.com",
              "currentPassword": "gato-negro-2026!"
            }
            """;

    @Test
    @DisplayName("PUT /api/v1/users/me cambia los datos del dueño del token y no los de otro")
    void shouldUpdateTheProfileOfTheTokenOwner() throws Exception {
        User user = UserTestDataBuilder.aUser().withPhoto("0193f0a0-0000-7000-8000-000000000001.jpg").build();
        when(updateProfileUseCase.update(any())).thenReturn(user);

        mockMvc.perform(put("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PROFILE_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photo").value("0193f0a0-0000-7000-8000-000000000001.jpg"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        verify(updateProfileUseCase).update(argThat(command ->
                command.userId().equals(user.getId()) && command.email().value().equals("nuevo@globalest.com")));
    }

    @Test
    @DisplayName("Editar el perfil, la contraseña o la foto sin sesión devuelve 401")
    void shouldRequireSessionToEditTheAccount() throws Exception {
        mockMvc.perform(put("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON).content(PROFILE_BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/v1/users/me/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"a\",\"newPassword\":\"una frase bien larga\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/v1/users/me/photo"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(updateProfileUseCase, changePasswordUseCase, profilePhotoUseCase);
    }

    @Test
    @DisplayName("PUT /api/v1/users/me/password con la contraseña actual mal devuelve 422, no 401")
    void shouldReturn422WhenCurrentPasswordIsWrong() throws Exception {
        User user = UserTestDataBuilder.aUser().build();
        doThrow(new WrongPasswordException()).when(changePasswordUseCase).change(eq(user.getId()), any(), any());

        mockMvc.perform(put("/api/v1/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"mala\",\"newPassword\":\"una frase bien larga\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.errorCode").value("WRONG_PASSWORD"));
    }

    private String bearer(User user) {
        Instant now = Instant.now();
        return "Bearer " + encodeJwt(user.getId(), user, now, now.plus(Duration.ofMinutes(15)));
    }

    private String encodeJwt(UUID userId, User user, Instant issuedAt, Instant expiresAt) {
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .subject(userId.toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .id(UuidV7.generate().toString())
                .claim("email", user.getEmail().value())
                .claim("username", user.getUsername())
                .claim("role", user.getRole().name())
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
