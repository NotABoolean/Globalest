package com.sebas.globalest.shared.infrastructure.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Qué es: las dos herramientas para trabajar con JWT: una los firma y otra los comprueba.
 *
 * <p>Para qué sirve: la primera se usa al iniciar sesión y la segunda en cada petición con token.
 *
 * <p>Por dentro: las dos usan la misma clave secreta (HS256). La segunda revisa la firma, la caducidad
 * y que el token lo haya emitido Globalest.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtCodecConfig {

    // jwtEncoder, se nutre de JwtProperties y SecretKeySpec para enviar (JwtEncoder) a -> NimbusAccessTokenIssuer
    @Bean
    public JwtEncoder jwtEncoder(JwtProperties props) {
        SecretKey secretKey = new SecretKeySpec(props.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
    }

    // jwtDecoder, se nutre de JwtProperties, SecretKeySpec y JwtValidators para enviar (JwtDecoder) a -> SecurityConfig (OAuth2 Resource Server)
    @Bean
    public JwtDecoder jwtDecoder(JwtProperties props) {
        SecretKey secretKey = new SecretKeySpec(props.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.issuer()));
        return decoder;
    }
}
