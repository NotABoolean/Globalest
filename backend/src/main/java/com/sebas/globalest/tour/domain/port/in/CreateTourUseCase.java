package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.Tour;

public interface CreateTourUseCase {
    Tour create(CreateTourCommand command);
}
