package com.sebas.globalest.assistant.infrastructure.config;

import com.sebas.globalest.assistant.application.service.RecommendToursService;
import com.sebas.globalest.assistant.application.service.TourRanking;
import com.sebas.globalest.assistant.domain.model.ModelPrices;
import com.sebas.globalest.assistant.domain.model.UsageLimits;
import com.sebas.globalest.assistant.domain.port.in.RecommendToursUseCase;
import com.sebas.globalest.assistant.domain.port.out.TextEmbedder;
import com.sebas.globalest.assistant.domain.port.out.TourPicker;
import com.sebas.globalest.assistant.domain.port.out.UsageLedger;
import com.sebas.globalest.assistant.infrastructure.adapter.out.gemini.GeminiClient;
import com.sebas.globalest.assistant.infrastructure.adapter.out.gemini.GeminiTextEmbedder;
import com.sebas.globalest.assistant.infrastructure.adapter.out.gemini.GeminiTourPicker;
import com.sebas.globalest.assistant.infrastructure.adapter.out.metrics.MeteredUsageLedger;
import com.sebas.globalest.assistant.infrastructure.adapter.out.persistence.UsagePostgresAdapter;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;

/**
 * Qué es: donde se montan las piezas del asistente.
 *
 * <p>Para qué sirve: con ASSISTANT_ENABLED sin poner, nada de esto existe: ni la ruta, ni la conexión con
 * Google. Aquí se elige también qué proveedor hay detrás de cada puerto.
 */
@Configuration
@ConditionalOnProperty("globalest.assistant.enabled")
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantConfig {

    @Bean
    ModelPrices assistantPrices(AssistantProperties properties) {
        return new ModelPrices(properties.embedding().usdPerMillion(),
                properties.picker().usdPerMillionInput(), properties.picker().usdPerMillionOutput());
    }

    @Bean
    UsageLedger usageLedger(
            JdbcClient jdbc,
            PlatformTransactionManager transactions,
            AssistantProperties properties,
            ModelPrices prices,
            Clock clock,
            MeterRegistry registry
    ) {
        var limits = new UsageLimits(properties.limits().perUserPerDay(),
                properties.limits().perDay(), properties.limits().usdPerMonth());
        var stored = new UsagePostgresAdapter(jdbc, new TransactionTemplate(transactions), limits, prices, clock);
        return new MeteredUsageLedger(stored, registry, prices);
    }

    @Bean
    TextEmbedder textEmbedder(AssistantProperties properties, JsonMapper jsonMapper) {
        var config = properties.embedding();
        return new GeminiTextEmbedder(new GeminiClient(config.baseUrl(), config.apiKey(), jsonMapper), config.model());
    }

    @Bean
    TourPicker tourPicker(AssistantProperties properties, JsonMapper jsonMapper) {
        var config = properties.picker();
        return new GeminiTourPicker(
                new GeminiClient(config.baseUrl(), config.apiKey(), jsonMapper), jsonMapper, config.model());
    }

    @Bean
    TourRanking tourRanking(TextEmbedder textEmbedder) {
        return new TourRanking(textEmbedder);
    }

    @Bean
    RecommendToursUseCase recommendToursUseCase(
            FindToursByRegionUseCase search,
            TourRanking ranking,
            TourPicker picker,
            UsageLedger usage,
            AssistantProperties properties
    ) {
        return new RecommendToursService(search, ranking, picker, usage, properties.minSimilarity());
    }
}
