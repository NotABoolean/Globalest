package com.sebas.globalest.tour.domain.port.in;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

public record CreateTourCommand(
        UUID authorId,
        AuthorRole authorRole,
        String name,
        String description,
        BigDecimal price,
        Duration duration,
        GeoLocation location,
        int capacity,
        boolean promoted
) {}
