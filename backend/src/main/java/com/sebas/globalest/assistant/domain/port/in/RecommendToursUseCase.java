package com.sebas.globalest.assistant.domain.port.in;

import com.sebas.globalest.assistant.domain.model.AssistantAnswer;
import com.sebas.globalest.assistant.domain.model.TravelerWish;

import java.util.UUID;

/**
 * Qué es: recomendar tours a partir de una frase.
 */
public interface RecommendToursUseCase {

    AssistantAnswer recommend(UUID userId, TravelerWish wish);

    int remainingToday(UUID userId);
}
