package com.sebas.globalest.tour.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: quién está mirando: una persona con cuenta o un invitado.
 *
 * <p>Para qué sirve: permite guardar historial también a quien no ha iniciado sesión.
 *
 * <p>Por dentro: al ser "sealed" solo existen esos dos casos, y Java avisa si en un switch olvidas
 * alguno.
 */
public sealed interface ViewerId permits ViewerId.AuthenticatedViewer, ViewerId.GuestViewer {
    UUID id();

    record AuthenticatedViewer(UUID id) implements ViewerId {
        public AuthenticatedViewer {
            Objects.requireNonNull(id, "El id del usuario autenticado no puede ser nulo.");
        }
    }

    record GuestViewer(UUID id) implements ViewerId {
        public GuestViewer {
            Objects.requireNonNull(id, "El id del perfil invitado no puede ser nulo.");
        }
    }
}
