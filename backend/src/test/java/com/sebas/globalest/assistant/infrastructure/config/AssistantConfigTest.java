package com.sebas.globalest.assistant.infrastructure.config;

import com.sebas.globalest.assistant.domain.port.in.RecommendToursUseCase;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class AssistantConfigTest {

    private static final String ON = "globalest.assistant.enabled=true";
    private static final String KEYS = "globalest.assistant.embedding.api-key=a";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AssistantConfig.class)
            .withBean(FindToursByRegionUseCase.class, () -> mock(FindToursByRegionUseCase.class))
            .withBean(JdbcClient.class, () -> mock(JdbcClient.class))
            .withBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class))
            .withBean(MeterRegistry.class, SimpleMeterRegistry::new)
            .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
            .withBean(Clock.class, Clock::systemUTC);

    @Test
    @DisplayName("Sin tocar nada está apagado")
    void isOffByDefault() {
        runner.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(RecommendToursUseCase.class));
    }

    @Test
    @DisplayName("Encendido y con clave, arranca con los límites acordados")
    void startsWithKey() {
        runner.withPropertyValues(ON, KEYS, "globalest.assistant.picker.api-key=b").run(context -> {
            assertThat(context).hasSingleBean(RecommendToursUseCase.class);
            var properties = context.getBean(AssistantProperties.class);
            assertThat(properties.limits().perUserPerDay()).isEqualTo(20);
            assertThat(properties.limits().perDay()).isEqualTo(200);
            assertThat(properties.limits().usdPerMonth()).isEqualByComparingTo("5");
            assertThat(properties.minSimilarity()).isZero();
        });
    }

    @Test
    @DisplayName("Encendido sin clave no arranca, y dice cuál falta")
    void failsWithoutKey() {
        runner.withPropertyValues(ON).run(context ->
                assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("GEMINI_API_KEY"));
    }

    @Test
    @DisplayName("Un proveedor que aún no existe tampoco arranca")
    void failsWithUnknownProvider() {
        runner.withPropertyValues(ON, KEYS, "globalest.assistant.picker.api-key=b", "globalest.assistant.picker.provider=ollama")
                .run(context -> assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("ollama"));
    }

    @Test
    @DisplayName("Una clave mal pegada no arranca, y el aviso no la enseña")
    void failsWithBrokenKey() {
        runner.withPropertyValues(ON, "globalest.assistant.embedding.api-key=AIza\u200BSECRETO", "globalest.assistant.picker.api-key=b")
                .run(context -> assertThat(context.getStartupFailure()).rootCause()
                        .hasMessageContaining("GEMINI_API_KEY").hasMessageNotContaining("SECRETO"));
    }
}
