package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;

import java.util.List;

public interface GetTourHistoryUseCase {
    List<Tour> getRecentHistory(ViewerId viewer, int limit);
}
