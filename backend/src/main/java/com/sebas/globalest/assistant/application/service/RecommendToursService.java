package com.sebas.globalest.assistant.application.service;

import com.sebas.globalest.assistant.domain.exception.AssistantUnavailableException;
import com.sebas.globalest.assistant.domain.model.AssistantAnswer;
import com.sebas.globalest.assistant.domain.model.Picks;
import com.sebas.globalest.assistant.domain.model.Recommendation;
import com.sebas.globalest.assistant.domain.model.Route;
import com.sebas.globalest.assistant.domain.model.RoutingRules;
import com.sebas.globalest.assistant.domain.model.TravelerWish;
import com.sebas.globalest.assistant.domain.model.UsageOutcome;
import com.sebas.globalest.assistant.domain.model.UsageReport;
import com.sebas.globalest.assistant.domain.port.in.RecommendToursUseCase;
import com.sebas.globalest.assistant.domain.port.out.TourPicker;
import com.sebas.globalest.assistant.domain.port.out.UsageLedger;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourSearchFilter;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;

import java.util.List;
import java.util.UUID;

/**
 * Qué es: el recorrido de una frase, de principio a fin.
 *
 * <p>Para qué sirve: prueba primero lo gratis. Si no basta, aparta una consulta, busca los tours parecidos,
 * deja elegir a la IA y comprueba lo que dice.
 *
 * <p>Por dentro: no lleva @Transactional a propósito. Esperar a la IA con una conexión de PostgreSQL en la
 * mano dejaría sin conexiones al resto de la app.
 */
public class RecommendToursService implements RecommendToursUseCase {

    // Con la frase suman 100 textos, lo que cabe en una sola llamada para crear vectores.
    public static final int MAX_TOURS = 99;
    public static final int MAX_CANDIDATES = 8;

    private final FindToursByRegionUseCase search;
    private final TourRanking ranking;
    private final TourPicker picker;
    private final UsageLedger usage;
    private final double minSimilarity;

    public RecommendToursService(
            FindToursByRegionUseCase search,
            TourRanking ranking,
            TourPicker picker,
            UsageLedger usage,
            double minSimilarity
    ) {
        this.search = search;
        this.ranking = ranking;
        this.picker = picker;
        this.usage = usage;
        this.minSimilarity = minSimilarity;
    }

    @Override
    public AssistantAnswer recommend(UUID userId, TravelerWish wish) {
        List<Tour> tours = search.searchGlobal(TourSearchFilter.empty(), MAX_TOURS);
        if (tours.isEmpty()) {
            return answer(userId, Route.NOTHING, List.of());
        }
        List<Recommendation> found = simpleSearch(wish);
        if (!found.isEmpty()) {
            return answer(userId, Route.SEARCH, found);
        }
        return askModel(userId, wish, tours);
    }

    @Override
    public int remainingToday(UUID userId) {
        return usage.remainingToday(userId);
    }

    private List<Recommendation> simpleSearch(TravelerWish wish) {
        return RoutingRules.searchTerms(wish)
                .map(terms -> search.searchGlobal(TourSearchFilter.parse(terms, null, null), MAX_TOURS).stream()
                        .filter(tour -> RoutingRules.mentions(tour, terms))
                        .limit(Recommendation.MAX_RESULTS)
                        .map(Recommendation::fromSearch)
                        .toList())
                .orElse(List.of());
    }

    private AssistantAnswer askModel(UUID userId, TravelerWish wish, List<Tour> tours) {
        UUID usageId = usage.open(userId);
        // Si algo falla a medias, se apunta lo gastado hasta ese momento.
        UsageReport report = new UsageReport(Route.MODEL, UsageOutcome.FAILED, 0, 0, 0);
        try {
            TourRanking.Ranking closest = ranking.closest(wish.text(), tours, MAX_CANDIDATES);
            report = new UsageReport(Route.MODEL, UsageOutcome.FAILED, closest.inputTokens(), 0, 0);

            if (minSimilarity > 0 && closest.tours().getFirst().similarity() < minSimilarity) {
                report = new UsageReport(Route.NOTHING, UsageOutcome.EMPTY, closest.inputTokens(), 0, 0);
                return answer(userId, Route.NOTHING, List.of());
            }

            List<Tour> candidates = closest.tours().stream().map(TourRanking.Scored::tour).toList();
            Picks picks = picker.pick(wish, candidates);
            report = new UsageReport(Route.MODEL, UsageOutcome.FAILED,
                    closest.inputTokens(), picks.inputTokens(), picks.outputTokens());
            if (!picks.picks().isEmpty() && !Recommendation.anyGenuine(picks.picks(), candidates)) {
                throw new AssistantUnavailableException("La IA eligió tours, pero ninguno se pudo comprobar", true);
            }
            List<Recommendation> verified = Recommendation.verified(picks.picks(), candidates);
            report = new UsageReport(Route.MODEL, verified.isEmpty() ? UsageOutcome.EMPTY : UsageOutcome.OK,
                    closest.inputTokens(), picks.inputTokens(), picks.outputTokens());
            return answer(userId, Route.MODEL, verified);
        } catch (AssistantUnavailableException ex) {
            if (!ex.mayHaveCost()) {
                report = new UsageReport(Route.MODEL, UsageOutcome.REJECTED, report.embeddingTokens(), 0, 0);
            }
            throw ex;
        } finally {
            usage.close(usageId, report);
        }
    }

    private AssistantAnswer answer(UUID userId, Route route, List<Recommendation> recommendations) {
        return new AssistantAnswer(route, recommendations, usage.remainingToday(userId));
    }
}
