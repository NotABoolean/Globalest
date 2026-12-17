package com.sebas.globalest.tour.domain.model;

import java.util.Objects;
import java.util.UUID;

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
