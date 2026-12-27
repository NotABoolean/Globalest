package com.sebas.globalest.user.infrastructure.adapter.out.security;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.user.domain.model.IssuedToken;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.out.AccessTokenIssuer;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Objects;

/**
 * Qué es: la pieza que fabrica los JWT de acceso.
 *
 * <p>Para qué sirve: con él, el cliente demuestra quién es sin que consultemos la base de datos en
 * cada petición.
 *
 * <p>Por dentro: escribe los datos (id, correo, usuario, rol y caducidad) y los firma con la clave
 * secreta. El contenido se puede leer, pero si alguien lo cambia la firma deja de encajar. Por eso
 * nunca debe llevar datos secretos.
 */
@Component
public class NimbusAccessTokenIssuer implements AccessTokenIssuer {

    private final JwtEncoder jwtEncoder;
    private final JwtProperties jwtProperties;

    public NimbusAccessTokenIssuer(JwtEncoder jwtEncoder, JwtProperties jwtProperties) {
        this.jwtEncoder = jwtEncoder;
        this.jwtProperties = jwtProperties;
    }

    // issueAccessToken, se nutre de User, Instant, JwtProperties, JwtEncoder y UuidV7 para enviar (IssuedToken) a -> LoginService y RefreshTokenService (vía AccessTokenIssuer)
    @Override
    public IssuedToken issueAccessToken(User user, Instant now) {
        Objects.requireNonNull(user, "El usuario no puede ser nulo.");
        Objects.requireNonNull(now, "El instante de emisión no puede ser nulo.");

        Instant expiresAt = now.plus(jwtProperties.accessTokenTtl());
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(UuidV7.generate().toString())
                .claim("email", user.getEmail().value())
                .claim("username", user.getUsername())
                .claim("role", user.getRole().name())
                .build();

        String tokenValue = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(tokenValue, expiresAt);
    }
}
