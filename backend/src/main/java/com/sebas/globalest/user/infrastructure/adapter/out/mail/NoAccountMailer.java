package com.sebas.globalest.user.infrastructure.adapter.out.mail;

import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.out.AccountMailer;
import org.springframework.stereotype.Component;

/**
 * Qué es: el correo de las cuentas mientras no hay proveedor: no envía nada.
 *
 * <p>Para qué sirve: el registro funciona igual que siempre. Al elegir proveedor, esta clase se cambia por la que
 * envíe de verdad y no hay que tocar nada más.
 */
@Component
public class NoAccountMailer implements AccountMailer {

    // accountCreated, se nutre de RegisterUserService (vía AccountMailer) y no envía nada
    @Override
    public void accountCreated(User user) {
        // Sin proveedor de correo todavía.
    }
}
