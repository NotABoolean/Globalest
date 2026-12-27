package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.in.WithdrawTourUseCase;
import com.sebas.globalest.tour.domain.port.out.TourHistoryPort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import com.sebas.globalest.user.domain.port.out.UserToursPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Qué es: el servicio que retira todos los tours de quien elimina su cuenta.
 *
 * <p>Para qué sirve: nadie se queda con una reserva de quien ya no está. Se cancela todo lo que no ha empezado,
 * también lo de esta semana.
 *
 * <p>Por dentro: participa en la transacción que abre DeleteAccountService.
 */
@Service
public class DeleteAuthorToursService implements UserToursPort {

    private final TourRepository tourRepository;
    private final WithdrawTourUseCase withdrawTour;
    private final TourHistoryPort tourHistory;

    public DeleteAuthorToursService(
            TourRepository tourRepository,
            WithdrawTourUseCase withdrawTour,
            TourHistoryPort tourHistory
    ) {
        this.tourRepository = tourRepository;
        this.withdrawTour = withdrawTour;
        this.tourHistory = tourHistory;
    }

    // removeAllOf, se nutre de TourRepository, WithdrawTourUseCase y TourHistoryPort para enviar (List<String>) a -> DeleteAccountService (vía UserToursPort)
    @Override
    @Transactional
    public List<String> removeAllOf(UUID userId) {
        for (Tour tour : tourRepository.findByAuthorId(userId, Integer.MAX_VALUE)) {
            withdrawTour.withdrawOnAccountClosure(tour.getId());
        }
        tourHistory.forget(new ViewerId.AuthenticatedViewer(userId));
        return tourRepository.purgeDeletedByAuthor(userId);
    }
}
