package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.InvalidCredentialsException;
import com.sebas.globalest.user.domain.model.AuthTokens;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.LoginCommand;
import com.sebas.globalest.user.domain.port.in.LoginUseCase;
import com.sebas.globalest.user.domain.port.out.AccessTokenIssuer;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Qué es: el servicio que comprueba quién eres al iniciar sesión.
 *
 * <p>Para qué sirve: recibe usuario (o correo) y contraseña y, si son correctos, entrega dos tokens:
 * uno corto para usar la API y otro largo para renovar la sesión.
 *
 * <p>Por dentro: busca al usuario, compara la contraseña con el hash guardado y emite los tokens.
 * Siempre responde el mismo error, falle el usuario o la contraseña, para no dar pistas a un atacante.
 */
// Sin @Transactional en clase: así Argon2id (lento a propósito) y Redis nunca retienen conexiones
// del pool HikariCP mientras validan una contraseña.
@Service
public class LoginService implements LoginUseCase {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenStore refreshTokenStore;
    private final Clock clock;
    // Hash de mentira. Se usa cuando el usuario no existe; mira el porqué dentro de login.
    private final PasswordHash dummyHash;

    public LoginService(
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            AccessTokenIssuer accessTokenIssuer,
            RefreshTokenStore refreshTokenStore,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.accessTokenIssuer = accessTokenIssuer;
        this.refreshTokenStore = refreshTokenStore;
        this.clock = clock;
        this.dummyHash = Objects.requireNonNullElse(
                passwordHasher.hash(new Password("dummy-timing-guard-password")),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$dummy")
        );
    }

    // login, se nutre de LoginCommand, UserRepository, PasswordHasher, AccessTokenIssuer, RefreshTokenStore y Clock para enviar (AuthTokens) a -> AuthController (vía LoginUseCase)
    @Override
    public AuthTokens login(LoginCommand command) {
        Objects.requireNonNull(command, "El comando de login no puede ser nulo.");

        // Calcular un hash cuesta trabajo. Cortamos aquí las contraseñas enormes para que no sirvan
        // para saturar el servidor.
        if (command.rawPassword().length() > Password.MAX_LENGTH) {
            throw new InvalidCredentialsException();
        }

        Optional<User> userOpt;
        // Si lleva "@" lo tratamos como correo; si no, como nombre de usuario.
        if (command.identifier().contains("@")) {
            userOpt = Email.isValid(command.identifier())
                    ? userRepository.findByEmail(new Email(command.identifier()))
                    : Optional.empty();
        } else {
            userOpt = userRepository.findByUsernameIgnoreCase(command.identifier());
        }

        if (userOpt.isEmpty()) {
            // El usuario no existe, pero comparamos igualmente con el hash de mentira. Así la
            // respuesta tarda parecido en los dos casos y nadie puede averiguar qué cuentas existen
            // midiendo el tiempo.
            passwordHasher.matches(command.rawPassword(), dummyHash);
            throw new InvalidCredentialsException();
        }

        User user = userOpt.get();
        if (!passwordHasher.matches(command.rawPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        Instant now = Instant.now(clock);
        // Contraseña correcta: creamos el token corto (JWT) y el largo (guardado en Redis).
        IssuedToken accessToken = accessTokenIssuer.issueAccessToken(user, now);
        IssuedToken refreshToken = refreshTokenStore.createAndStore(user.getId(), now);

        return new AuthTokens(accessToken, refreshToken);
    }
}
