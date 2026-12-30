package com.sebas.globalest.assistant;

import com.sebas.globalest.assistant.domain.model.TravelerWish;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprueba las frases sin gastar IA: si un tour de ejemplo cambia de nombre, avisa aquí.
 */
class EvaluationCasesTest {

    private static List<AssistantEvaluationTest.Case> cases(String file) throws IOException {
        return AssistantEvaluationTest.read(file, new TypeReference<>() {
        });
    }

    @Test
    @DisplayName("Las frases son válidas y sus tours existen en los datos de ejemplo")
    void casesAreValid() throws IOException {
        String seeder = Files.readString(Path.of("src/main/java/com/sebas/globalest/shared/infrastructure/dev/DevDataSeeder.java"));
        for (String file : List.of("casos.json", "ajuste.json")) {
            assertThat(cases(file)).allSatisfy(item -> {
                assertThat(TravelerWish.of(item.wish(), item.language()).text()).isEqualTo(item.wish());
                assertThat(item.expected()).allSatisfy(name -> assertThat(seeder).contains("\"" + name + "\""));
            });
        }
    }

    @Test
    @DisplayName("Son 16 con respuesta y 4 sin ella, y ninguna se repite en las de ajuste")
    void casesAreBalanced() throws IOException {
        List<AssistantEvaluationTest.Case> cases = cases("casos.json");

        assertThat(cases.stream().filter(item -> !item.expected().isEmpty())).hasSize(16);
        assertThat(cases.stream().filter(item -> item.expected().isEmpty())).hasSize(4);
        assertThat(cases).extracting(AssistantEvaluationTest.Case::wish)
                .doesNotHaveDuplicates()
                .doesNotContainAnyElementsOf(cases("ajuste.json").stream().map(AssistantEvaluationTest.Case::wish).toList());
    }
}
