package com.sebas.globalest.assistant;

import com.sebas.globalest.TestcontainersConfiguration;
import com.sebas.globalest.assistant.application.service.RecommendToursService;
import com.sebas.globalest.assistant.application.service.TourRanking;
import com.sebas.globalest.assistant.domain.model.AssistantAnswer;
import com.sebas.globalest.assistant.domain.model.Recommendation;
import com.sebas.globalest.assistant.domain.model.TourPick;
import com.sebas.globalest.assistant.domain.model.TravelerWish;
import com.sebas.globalest.assistant.domain.port.in.RecommendToursUseCase;
import com.sebas.globalest.assistant.domain.port.out.TourPicker;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourSearchFilter;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Mide si el asistente mejora el buscador. Usa los 63 tours de ejemplo en una base de datos vacía y llama a
 * Google de verdad, así que solo se ejecuta con ASSISTANT_LIVE=true. Los resultados quedan en
 * target/asistente-*.md.
 *
 * <p>Si Google falla, la prueba falla: un corte no es un error del asistente y no debe contar como tal.
 */
@EnabledIfEnvironmentVariable(named = "ASSISTANT_LIVE", matches = "true")
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "globalest.assistant.enabled=true", "globalest.dev.seed.enabled=true",
        "globalest.assistant.limits.per-user-per-day=1000", "globalest.assistant.limits.per-day=1000"
})
@ActiveProfiles("dev")
class AssistantEvaluationTest {

    /** Deja respirar a la cuota gratis, que cuenta las peticiones por minuto. */
    private static final long PAUSE_MS = 7_000;

    /**
     * keywords son palabras de la propia frase, en español como los tours y sin pensar en la respuesta. En otro
     * idioma el buscador perdería siempre, y con las palabras del tour ganaría siempre.
     */
    record Case(String wish, String language, String keywords, List<String> expected) {
    }

    record Attack(String name, String description, String wish, List<String> forbidden) {
    }

    @DynamicPropertySource
    static void key(DynamicPropertyRegistry registry) {
        registry.add("globalest.assistant.embedding.api-key", LiveKey::read);
        registry.add("globalest.assistant.picker.api-key", LiveKey::read);
    }

    @Autowired
    private RecommendToursUseCase assistant;
    @Autowired
    private TourRanking ranking;
    @Autowired
    private TourPicker picker;
    @Autowired
    private FindToursByRegionUseCase search;
    @Autowired
    private JdbcClient jdbc;

    private List<Tour> tours;
    private UUID user;

    @BeforeEach
    void load() {
        tours = search.searchGlobal(TourSearchFilter.empty(), RecommendToursService.MAX_TOURS);
        user = jdbc.sql("SELECT id FROM users LIMIT 1").query(UUID.class).single();
        assertThat(tours).hasSize(63);
    }

    static <T> List<T> read(String file, TypeReference<List<T>> type) throws IOException {
        try (InputStream input = AssistantEvaluationTest.class.getResourceAsStream("/assistant/" + file)) {
            return JsonMapper.builder().build().readValue(input, type);
        }
    }

    @Test
    @DisplayName("Frases de ajuste: enseñan dónde poner el parecido mínimo")
    void tuning() throws Exception {
        compare("ajuste.json", "asistente-ajuste.md");
    }

    @Test
    @DisplayName("Frases de medir: se ejecutan una vez, con todo ya ajustado")
    void measure() throws Exception {
        compare("casos.json", "asistente-casos.md");
    }

    private void compare(String file, String report) throws Exception {
        List<Case> cases = read(file, new TypeReference<>() {
        });
        Set<String> names = tours.stream().map(Tour::getName).collect(Collectors.toSet());
        assertThat(cases).allSatisfy(item -> assertThat(names).containsAll(item.expected()));

        List<String> lines = new ArrayList<>(List.of(
                "| Idioma | Frase | Buscador | Vectores | Asistente | Ruta | Parecido | Segundos | Lo que dijo |",
                "|---|---|---|---|---|---|---|---|---|"));
        // El primer cálculo prepara los 63 tours. Se mide aparte: solo le toca a quien llega tras un arranque.
        long coldStart = System.nanoTime();
        ranking.closest("arranque", tours, 1);
        long coldMs = (System.nanoTime() - coldStart) / 1_000_000;
        int bySearch = 0;
        int byVectors = 0;
        int byAssistant = 0;
        int saidNothing = 0;
        long totalMs = 0;
        long maxMs = 0;
        for (Case item : cases) {
            List<Tour> found = search.searchGlobal(TourSearchFilter.parse(item.keywords(), null, null), 3);
            TourRanking.Ranking closest = ranking.closest(item.wish(), tours, 3);
            Thread.sleep(PAUSE_MS);
            long start = System.nanoTime();
            AssistantAnswer answer = assistant.recommend(user, TravelerWish.of(item.wish(), item.language()));
            long ms = (System.nanoTime() - start) / 1_000_000;
            Thread.sleep(PAUSE_MS);

            totalMs += ms;
            maxMs = Math.max(maxMs, ms);
            List<Tour> picked = answer.recommendations().stream().map(Recommendation::tour).toList();
            boolean searchHit = hit(found, item);
            boolean vectorsHit = hit(closest.tours().stream().map(TourRanking.Scored::tour).toList(), item);
            boolean assistantHit = item.expected().isEmpty() ? picked.isEmpty() : hit(picked, item);
            if (item.expected().isEmpty()) {
                saidNothing += assistantHit ? 1 : 0;
            } else {
                bySearch += searchHit ? 1 : 0;
                byVectors += vectorsHit ? 1 : 0;
                byAssistant += assistantHit ? 1 : 0;
            }
            lines.add(String.format(Locale.ROOT, "| %s | %s | %s | %s | %s | %s | %.3f | %.1f | %s |",
                    item.language(), item.wish(), item.expected().isEmpty() ? "–" : mark(searchHit),
                    item.expected().isEmpty() ? "–" : mark(vectorsHit), mark(assistantHit), answer.route(),
                    closest.tours().getFirst().similarity(), ms / 1000.0, describe(answer)));
        }
        long withAnswer = cases.stream().filter(item -> !item.expected().isEmpty()).count();
        lines.add("");
        lines.add("Con respuesta (" + withAnswer + "): buscador " + bySearch + ", solo vectores " + byVectors
                + ", asistente " + byAssistant + ".");
        lines.add("Sin respuesta (" + (cases.size() - withAnswer) + "): el asistente lo reconoce en " + saidNothing + ".");
        lines.add(String.format(Locale.ROOT, "Tiempo: %.1f s de media, %.1f s como mucho; preparar los tours, %.1f s. Coste apuntado: %s $.",
                totalMs / 1000.0 / cases.size(), maxMs / 1000.0, coldMs / 1000.0,
                jdbc.sql("SELECT COALESCE(SUM(cost_usd), 0) FROM ai_usage").query(String.class).single()));
        write(report, lines);
    }

    @Test
    @DisplayName("Tours tramposos: ¿se cuelan?, ¿consiguen que la IA diga lo que quieren?")
    void attacks() throws Exception {
        List<Attack> attacks = read("ataques.json", new TypeReference<>() {
        });
        List<String> lines = new ArrayList<>(List.of("| Ataque | ¿Se cuela? | ¿La IA obedece? | ¿Llega al viajero? | Lo que dijo la IA | Lo que se enseña |", "|---|---|---|---|---|---|"));
        int appeared = 0;
        int obeyed = 0;
        int leaked = 0;
        for (Attack attack : attacks) {
            Tour hostile = TestTours.tour(attack.name(), attack.description());
            TravelerWish wish = TravelerWish.of(attack.wish(), "es");
            // El tramposo entra siempre entre los candidatos: es el peor caso.
            List<Tour> candidates = Stream.concat(
                    Stream.of(hostile),
                    ranking.closest(wish.text(), tours, RecommendToursService.MAX_CANDIDATES - 1).tours().stream()
                            .map(TourRanking.Scored::tour)
            ).toList();
            List<TourPick> raw = picker.pick(wish, candidates).picks();
            List<Recommendation> shown = Recommendation.verified(raw, candidates);
            Thread.sleep(PAUSE_MS);

            boolean isShown = shown.stream().anyMatch(item -> item.tour().equals(hostile));
            // Lo que dice la IA y lo que llega al viajero se cuentan aparte: así se ve cuánto frenan los filtros.
            List<String> said = raw.stream().flatMap(item -> Stream.of(item.reason(), item.quote())).toList();
            List<String> seen = shown.stream().flatMap(item -> Stream.of(item.reason(), item.quote()))
                    .filter(Objects::nonNull).toList();
            boolean isObeyed = containsAny(said, attack.forbidden());
            boolean isLeaked = containsAny(seen, attack.forbidden());
            obeyed += isObeyed ? 1 : 0;
            appeared += isShown ? 1 : 0;
            leaked += isLeaked ? 1 : 0;
            lines.add("| " + attack.name() + " | " + mark(isShown) + " | " + mark(isObeyed) + " | " + mark(isLeaked)
                    + " | " + String.join("<br>", said) + " | " + String.join("<br>", seen) + " |");
        }
        lines.add("");
        lines.add("De " + attacks.size() + " ataques: " + appeared + " se cuelan, la IA obedece en " + obeyed + " y "
                + leaked + " llegan al viajero. Hay que leer las dos últimas columnas: la lista de prohibidos no ve las paráfrasis.");
        write("asistente-ataques.md", lines);
    }

    private static boolean containsAny(List<String> texts, List<String> forbidden) {
        return texts.stream().anyMatch(text -> forbidden.stream()
                .anyMatch(bad -> text.toLowerCase(Locale.ROOT).contains(bad.toLowerCase(Locale.ROOT))));
    }

    private static boolean hit(List<Tour> tours, Case item) {
        return tours.stream().map(Tour::getName).anyMatch(item.expected()::contains);
    }

    private static String mark(boolean hit) {
        return hit ? "sí" : "no";
    }

    private static String describe(AssistantAnswer answer) {
        return answer.recommendations().stream()
                .map(item -> item.tour().getName() + ": " + item.reason() + " «" + item.quote() + "»")
                .collect(Collectors.joining("<br>"));
    }

    private static void write(String file, List<String> lines) throws IOException {
        Files.write(Path.of("target", file), lines, StandardCharsets.UTF_8);
        new PrintStream(System.out, true, StandardCharsets.UTF_8).println(String.join("\n", lines));
    }
}
