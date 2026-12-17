package com.sebas.globalest.tour.domain.port.out;

import com.sebas.globalest.tour.domain.model.ViewerId;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TourHistoryPort {
    void recordView(ViewerId viewer, UUID tourId, Instant viewedAt);
    List<UUID> getRecentTourIds(ViewerId viewer, int limit);
}
