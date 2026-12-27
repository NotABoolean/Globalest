package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.ForceMajeure;

import java.util.UUID;

/**
 * Qué es: la puerta de entrada para que un autor retire su tour.
 *
 * <p>Por dentro: la implementa WithdrawTourService.
 */
public interface WithdrawTourUseCase {
    /**
     * forceMajeure es null si no se alega. Hace falta si hay plazas reservadas en los próximos 7 días.
     */
    void withdraw(UUID tourId, UUID requesterId, ForceMajeure forceMajeure);

    /**
     * Lo retira porque su autor cierra la cuenta. No mira el plazo de 7 días: quien se va, se va.
     */
    void withdrawOnAccountClosure(UUID tourId);
}
