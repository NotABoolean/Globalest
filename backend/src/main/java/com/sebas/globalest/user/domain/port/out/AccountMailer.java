package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.User;

/**
 * Qué es: lo que una cuenta necesita para escribirle un correo a su dueño.
 *
 * <p>Para qué sirve: deja preparado el sitio del correo de confirmación. El registro ya avisa aquí y no sabe
 * quién lo envía ni con qué proveedor.
 *
 * <p>Por dentro: hoy la implementa NoAccountMailer, que no envía nada. Quien la sustituya no debe hacer esperar
 * al registro: un servidor de correo puede tardar segundos.
 */
public interface AccountMailer {
    /**
     * La cuenta ya está guardada: es el momento de pedir que confirme su dirección.
     */
    void accountCreated(User user);
}
