package com.sebas.globalest.assistant.infrastructure.adapter.out.metrics;

import com.sebas.globalest.assistant.domain.model.ModelPrices;
import com.sebas.globalest.assistant.domain.model.UsageReport;
import com.sebas.globalest.assistant.domain.port.out.UsageLedger;
import io.micrometer.core.instrument.MeterRegistry;

import java.util.UUID;

/**
 * Qué es: envuelve al cuaderno de consumo y cuenta lo mismo para Grafana.
 *
 * <p>Para qué sirve: ver de un vistazo cuántas consultas, tokens y dólares se van.
 *
 * <p>Por dentro: solo suma totales. Nunca pone de quién es cada consulta.
 */
public class MeteredUsageLedger implements UsageLedger {

    private final UsageLedger ledger;
    private final MeterRegistry registry;
    private final ModelPrices prices;

    public MeteredUsageLedger(UsageLedger ledger, MeterRegistry registry, ModelPrices prices) {
        this.ledger = ledger;
        this.registry = registry;
        this.prices = prices;
    }

    @Override
    public UUID open(UUID userId) {
        return ledger.open(userId);
    }

    @Override
    public void close(UUID usageId, UsageReport report) {
        ledger.close(usageId, report);
        registry.counter("assistant.requests", "route", report.route().name(), "outcome", report.outcome().name())
                .increment();
        registry.counter("assistant.tokens", "type", "embedding").increment(report.embeddingTokens());
        registry.counter("assistant.tokens", "type", "input").increment(report.inputTokens());
        registry.counter("assistant.tokens", "type", "output").increment(report.outputTokens());
        registry.counter("assistant.cost.usd").increment(prices.charge(report).doubleValue());
    }

    @Override
    public int remainingToday(UUID userId) {
        return ledger.remainingToday(userId);
    }
}
