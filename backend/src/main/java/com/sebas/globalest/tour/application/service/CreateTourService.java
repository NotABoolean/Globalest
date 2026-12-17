package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.port.in.CreateTourCommand;
import com.sebas.globalest.tour.domain.port.in.CreateTourUseCase;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

@Service
public class CreateTourService implements CreateTourUseCase {

    private final TourRepository tourRepository;
    private final Clock clock;

    public CreateTourService(TourRepository tourRepository, Clock clock) {
        this.tourRepository = tourRepository;
        this.clock = clock;
    }

    // create, se nutre de CreateTourCommand, Clock, Tour.create y TourRepository para enviar (Tour) a -> TourController (vía CreateTourUseCase)
    @Override
    @Transactional
    public Tour create(CreateTourCommand command) {
        Objects.requireNonNull(command, "El comando de creación de tour no puede ser nulo.");

        Tour tour = Tour.create(
                command.authorId(),
                command.authorRole(),
                command.name(),
                command.description(),
                command.price(),
                command.duration(),
                command.location(),
                command.capacity(),
                command.promoted(),
                command.categories(),
                command.imageUrls(),
                Instant.now(clock)
        );

        return tourRepository.save(tour);
    }
}
