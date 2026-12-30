package com.sebas.globalest.assistant.domain.model;

import com.sebas.globalest.tour.domain.model.Tour;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: un tour recomendado, ya comprobado.
 *
 * <p>Para qué sirve: garantiza que el tour existe y que la cita está en su descripción. El nombre y el
 * precio salen del tour, nunca de la IA.
 *
 * <p>Por dentro: el motivo o la cita faltan si no pasan {@link ReasonGuard}. Faltan los dos si el tour viene
 * del buscador.
 */
public record Recommendation(Tour tour, String reason, String quote) {

    public static final int MAX_RESULTS = 3;
    public static final int MIN_QUOTE_LENGTH = 10;

    public Recommendation {
        Objects.requireNonNull(tour, "El tour es obligatorio.");
    }

    public static Recommendation fromSearch(Tour tour) {
        return new Recommendation(tour, null, null);
    }

    /**
     * Se queda con las elecciones que se sostienen. Cada una se juzga por separado: una mala no estropea
     * las demás.
     */
    public static List<Recommendation> verified(List<TourPick> picks, List<Tour> candidates) {
        Map<UUID, Tour> pending = new HashMap<>();
        candidates.forEach(tour -> pending.put(tour.getId(), tour));

        return picks.stream()
                .filter(pick -> isGenuine(pick, pending))
                // Al sacarlo del mapa, un tour repetido ya no se encuentra.
                .map(pick -> new Recommendation(
                        pending.remove(pick.tourId()),
                        ReasonGuard.clean(pick.reason()).orElse(null),
                        ReasonGuard.isOffer(pick.quote()) ? null : pick.quote()))
                .filter(item -> item.reason() != null || item.quote() != null)
                .limit(MAX_RESULTS)
                .toList();
    }

    /**
     * Dice si alguna elección se sostiene, aunque luego se oculte por anunciar una oferta. Si la IA elige y
     * ninguna se sostiene, ha fallado ella: no es que no haya tours.
     */
    public static boolean anyGenuine(List<TourPick> picks, List<Tour> candidates) {
        Map<UUID, Tour> byId = new HashMap<>();
        candidates.forEach(tour -> byId.put(tour.getId(), tour));
        return picks.stream().anyMatch(pick -> isGenuine(pick, byId));
    }

    private static boolean isGenuine(TourPick pick, Map<UUID, Tour> tours) {
        return pick.tourId() != null
                && tours.containsKey(pick.tourId())
                && isRealQuote(pick.quote(), tours.get(pick.tourId()));
    }

    private static boolean isRealQuote(String quote, Tour tour) {
        return quote != null
                && quote.strip().length() >= MIN_QUOTE_LENGTH
                && tour.getDescription().contains(quote);
    }
}
