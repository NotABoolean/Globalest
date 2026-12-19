package com.sebas.globalest.tour.domain.model;

/**
 * Qué es: el tipo de cuenta de quien publica el tour.
 *
 * <p>Para qué sirve: se parece a Role, del módulo user, pero está separado para que los dos módulos no
 * dependan entre sí.
 */
public enum AuthorRole {
    TRAVELER, COMPANY
}
