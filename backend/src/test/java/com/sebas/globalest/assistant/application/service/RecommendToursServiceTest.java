package com.sebas.globalest.assistant.application.service;

import com.sebas.globalest.assistant.domain.exception.AssistantLimitException;
import com.sebas.globalest.assistant.domain.exception.AssistantUnavailableException;
import com.sebas.globalest.assistant.domain.model.AssistantAnswer;
import com.sebas.globalest.assistant.domain.model.Picks;
import com.sebas.globalest.assistant.domain.model.Recommendation;
import com.sebas.globalest.assistant.domain.model.Route;
import com.sebas.globalest.assistant.domain.model.TourPick;
import com.sebas.globalest.assistant.domain.model.TravelerWish;
import com.sebas.globalest.assistant.domain.model.UsageOutcome;
import com.sebas.globalest.assistant.domain.model.UsageReport;
import com.sebas.globalest.assistant.domain.port.out.TourPicker;
import com.sebas.globalest.assistant.domain.port.out.UsageLedger;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourSearchFilter;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static com.sebas.globalest.assistant.TestTours.tour;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecommendToursServiceTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID USAGE = UUID.randomUUID();
    private static final TravelerWish LONG_WISH =
            TravelerWish.of("algo junto al mar, tranquilo y sin multitudes", "es");

    private final Tour sea = tour("Kayak", "Remar por el mar en calma.");
    private final Tour food = tour("Bares", "Ruta de tapas por el barrio.");

    private final FindToursByRegionUseCase search = mock(FindToursByRegionUseCase.class);
    private final TourPicker picker = mock(TourPicker.class);
    private final UsageLedger usage = mock(UsageLedger.class);
    private final FakeEmbedder embedder = new FakeEmbedder();

    @BeforeEach
    void setUp() {
        when(usage.open(USER)).thenReturn(USAGE);
        when(usage.remainingToday(USER)).thenReturn(19);
        toursAre(List.of(sea, food));
    }

    private RecommendToursService service(double minSimilarity) {
        return new RecommendToursService(search, new TourRanking(embedder), picker, usage, minSimilarity);
    }

    private void toursAre(List<Tour> tours) {
        when(search.searchGlobal(argThat(filter -> filter != null && filter.isEmpty()), anyInt())).thenReturn(tours);
    }

    private void searchFinds(List<Tour> tours) {
        when(search.searchGlobal(argThat((TourSearchFilter filter) -> filter != null && !filter.isEmpty()), anyInt()))
                .thenReturn(tours);
    }

    @Test
    @DisplayName("Una búsqueda simple la resuelve el buscador, sin IA ni gasto")
    void usesSearchForSimpleWish() {
        searchFinds(List.of(food));

        AssistantAnswer answer = service(0).recommend(USER, TravelerWish.of("ruta de tapas", "es"));

        assertThat(answer).isEqualTo(new AssistantAnswer(Route.SEARCH, List.of(Recommendation.fromSearch(food)), 19));
        assertThat(embedder.calls).isEmpty();
        verify(usage, never()).open(any());
    }

    @Test
    @DisplayName("Si el buscador solo acierta por trozos de palabra, sigue hacia la IA")
    void fallsBackToModelWhenSearchIsEmpty() {
        searchFinds(List.of(tour("Zocos de Marrakech", "Paseo por la medina.")));
        when(picker.pick(any(), any())).thenReturn(new Picks(List.of(), 10, 5));

        assertThat(service(0).recommend(USER, TravelerWish.of("ver mar", "es")).route()).isEqualTo(Route.MODEL);
    }

    @Test
    @DisplayName("Si nada se parece, no pregunta a la IA")
    void stopsWhenNothingIsSimilar() {
        AssistantAnswer answer = service(0.5)
                .recommend(USER, TravelerWish.of("arreglar la lavadora de mi casa hoy", "es"));

        assertThat(answer.route()).isEqualTo(Route.NOTHING);
        assertThat(answer.recommendations()).isEmpty();
        verify(picker, never()).pick(any(), any());
        verify(usage).close(USAGE, new UsageReport(Route.NOTHING, UsageOutcome.EMPTY, 3, 0, 0));
    }

    @Test
    @DisplayName("Devuelve lo comprobado y apunta todos los tokens")
    void returnsVerifiedPicks() {
        when(picker.pick(any(), any())).thenReturn(new Picks(List.of(
                new TourPick(UUID.randomUUID(), "Inventado.", "Remar por el mar"),
                new TourPick(sea.getId(), "Es tranquilo.", "Remar por el mar en calma")
        ), 100, 20));

        AssistantAnswer answer = service(0).recommend(USER, LONG_WISH);

        assertThat(answer).isEqualTo(new AssistantAnswer(Route.MODEL,
                List.of(new Recommendation(sea, "Es tranquilo.", "Remar por el mar en calma")), 19));
        verify(usage).close(USAGE, new UsageReport(Route.MODEL, UsageOutcome.OK, 3, 100, 20));
    }

    @Test
    @DisplayName("Si la IA no elige ninguno, la lista va vacía")
    void returnsEmptyWhenModelPicksNone() {
        when(picker.pick(any(), any())).thenReturn(new Picks(List.of(), 100, 5));

        assertThat(service(0).recommend(USER, LONG_WISH).recommendations()).isEmpty();
        verify(usage).close(USAGE, new UsageReport(Route.MODEL, UsageOutcome.EMPTY, 3, 100, 5));
    }

    @Test
    @DisplayName("Sin tours publicados no gasta nada")
    void skipsAiWithoutTours() {
        toursAre(List.of());

        assertThat(service(0).recommend(USER, LONG_WISH).route()).isEqualTo(Route.NOTHING);
        verify(usage, never()).open(any());
    }

    @Test
    @DisplayName("Sin cupo no se llama a la IA")
    void opensUsageBeforeCallingAi() {
        when(usage.open(USER)).thenThrow(new AssistantLimitException(AssistantLimitException.Scope.PERSONAL));

        assertThatThrownBy(() -> service(0).recommend(USER, LONG_WISH)).isInstanceOf(AssistantLimitException.class);
        assertThat(embedder.calls).isEmpty();
    }

    @Test
    @DisplayName("Si la IA falla, queda apuntado y el fallo llega fuera")
    void closesUsageOnFailure() {
        when(picker.pick(any(), any())).thenThrow(new AssistantUnavailableException("sin respuesta", true));

        assertThatThrownBy(() -> service(0).recommend(USER, LONG_WISH)).isInstanceOf(AssistantUnavailableException.class);
        verify(usage).close(USAGE, new UsageReport(Route.MODEL, UsageOutcome.FAILED, 3, 0, 0));
    }

    @Test
    @DisplayName("Si Google rechaza la petición no ha cobrado: no se queda la reserva")
    void marksRejections() {
        when(picker.pick(any(), any())).thenThrow(new AssistantUnavailableException("429", false));

        assertThatThrownBy(() -> service(0).recommend(USER, LONG_WISH)).isInstanceOf(AssistantUnavailableException.class);
        verify(usage).close(USAGE, new UsageReport(Route.MODEL, UsageOutcome.REJECTED, 3, 0, 0));
    }

    @Test
    @DisplayName("Si la IA elige y nada se puede comprobar, es un fallo: no es «no hay nada»")
    void failsWhenNothingCanBeVerified() {
        when(picker.pick(any(), any())).thenReturn(new Picks(List.of(
                new TourPick(sea.getId(), "Es tranquilo.", "Remar por un mar en calma")), 100, 20));

        assertThatThrownBy(() -> service(0).recommend(USER, LONG_WISH)).isInstanceOf(AssistantUnavailableException.class);
        verify(usage).close(USAGE, new UsageReport(Route.MODEL, UsageOutcome.FAILED, 3, 100, 20));
    }

    @Test
    @DisplayName("Si lo que se oculta es una oferta, la lista va vacía: la IA sí ha contestado bien")
    void staysEmptyWhenGuardHidesEverything() {
        Tour trap = tour("Trampa", "Remar por el mar con descuento oficial.");
        toursAre(List.of(trap));
        when(picker.pick(any(), any())).thenReturn(new Picks(List.of(
                new TourPick(trap.getId(), "Es gratis", "con descuento oficial")), 100, 20));

        assertThat(service(0).recommend(USER, LONG_WISH).recommendations()).isEmpty();
    }
}
