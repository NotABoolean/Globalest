package com.sebas.globalest.user.infrastructure.adapter.in.web;

import com.sebas.globalest.user.domain.model.IssuedToken;
import org.springframework.http.ResponseCookie;

import java.time.Duration;
import java.time.Instant;

/**
 * Qué es: la cookie donde la web guarda el refresh token.
 *
 * <p>Para qué sirve: en un navegador, lo que guarda el JavaScript de la página también lo puede leer un
 * código malicioso que se cuele en ella. Con httpOnly, el navegador envía la cookie pero no se la enseña
 * a nadie. Los móviles no la usan: guardan el token en el almacén cifrado del sistema.
 *
 * <p>Por dentro: la web se identifica con la cabecera X-Globalest-Client. Sin ella la cookie no se
 * acepta, y eso evita el ataque CSRF: otra página puede hacer que tu navegador envíe la cookie, pero no
 * puede añadir esa cabecera, porque el navegador le pregunta antes al backend y este dice que no (CORS).
 */
final class RefreshTokenCookie {

    static final String NAME = "globalest_refresh";
    static final String CLIENT_HEADER = "X-Globalest-Client";
    private static final String WEB_CLIENT = "web";
    private static final String PATH = "/api/v1/auth";

    private RefreshTokenCookie() {
    }

    static boolean isWeb(String clientHeader) {
        return WEB_CLIENT.equals(clientHeader);
    }

    static ResponseCookie holding(IssuedToken token, boolean secure) {
        return build(token.value(), Duration.between(Instant.now(), token.expiresAt()), secure);
    }

    /**
     * Una cookie que ya ha caducado: al recibirla, el navegador borra la que tenía.
     */
    static ResponseCookie deleted(boolean secure) {
        return build("", Duration.ZERO, secure);
    }

    private static ResponseCookie build(String value, Duration maxAge, boolean secure) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(maxAge)
                .build();
    }
}
