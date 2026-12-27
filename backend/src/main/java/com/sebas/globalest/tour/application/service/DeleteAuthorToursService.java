package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.in.DeleteTourUseCase;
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
 * <p>Para qué sirve: cada tour se elimina con las mismas reglas que si lo borrara a mano, así que sus
 * reservas próximas también se cancelan.
 *
 * <p>Por dentro: participa en la transacción que abre DeleteAccountService.
 */
@Service
public class DeleteAuthorToursService implements UserToursPort {

    private final TourRepository tourRepository;
    private final DeleteTourUseCase deleteTour;
    private final TourHistoryPort tourHistory;

    public DeleteAuthorToursService(
            TourRepository tourRepository,
            DeleteTourUseCase deleteTour,
            TourHistoryPort tourHistory
    ) {
        this.tourRepository = tourRepository;
        this.deleteTour = deleteTour;
        this.tourHistory = tourHistory;
    }

    // removeAllOf, se nutre de TourRepository, DeleteTourUseCase y TourHistoryPort para enviar (List<String>) a -> DeleteAccountService (vía UserToursPort)
    @Override
    @Transactional
    public List<String> removeAllOf(UUID userId) {
        for (Tour tour : tourRepository.findByAuthorId(userId, Integer.MAX_VALUE)) {
            deleteTour.delete(tour.getId(), userId);
        }
        tourHistory.forget(new ViewerId.AuthenticatedViewer(userId));
        return tourRepository.purgeDeletedByAuthor(userId);
    }
}
