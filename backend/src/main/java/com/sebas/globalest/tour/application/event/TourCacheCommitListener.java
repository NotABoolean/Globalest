package com.sebas.globalest.tour.application.event;

import com.sebas.globalest.tour.domain.port.out.TourCachePort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class TourCacheCommitListener {

    private final TourCachePort tourCachePort;

    public TourCacheCommitListener(TourCachePort tourCachePort) {
        this.tourCachePort = tourCachePort;
    }

    // onTourCreated, se nutre de TourCreatedEvent y TourCachePort para enviar (void) a -> TourCachePort (disparado tras commit por CreateTourService)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTourCreated(TourCreatedEvent event) {
        tourCachePort.put(event.tour());
    }
}
