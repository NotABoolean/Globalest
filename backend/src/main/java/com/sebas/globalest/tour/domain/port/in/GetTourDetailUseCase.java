package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;

import java.util.UUID;

public interface GetTourDetailUseCase {
    Tour getById(UUID tourId, ViewerId viewer);
}
