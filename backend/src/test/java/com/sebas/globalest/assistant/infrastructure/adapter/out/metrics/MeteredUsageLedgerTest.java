package com.sebas.globalest.assistant.infrastructure.adapter.out.metrics;

import com.sebas.globalest.assistant.domain.model.ModelPrices;
import com.sebas.globalest.assistant.domain.model.Route;
import com.sebas.globalest.assistant.domain.model.UsageOutcome;
import com.sebas.globalest.assistant.domain.model.UsageReport;
import com.sebas.globalest.assistant.domain.port.out.UsageLedger;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MeteredUsageLedgerTest {

    @Test
    @DisplayName("Publica consultas, tokens y dinero, sin decir de quién")
    void publishesWithoutPersonalData() {
        var registry = new SimpleMeterRegistry();
        var real = mock(UsageLedger.class);
        var ledger = new MeteredUsageLedger(real, registry,
                new ModelPrices(new BigDecimal("0.20"), new BigDecimal("0.30"), new BigDecimal("2.50")));
        UUID user = UUID.randomUUID();
        UUID usage = UUID.randomUUID();
        var report = new UsageReport(Route.MODEL, UsageOutcome.OK, 50, 1500, 300);
        when(real.open(user)).thenReturn(usage);

        ledger.close(ledger.open(user), report);

        verify(real).close(usage, report);
        assertThat(registry.get("assistant.requests").tag("route", "MODEL").tag("outcome", "OK").counter().count()).isEqualTo(1);
        assertThat(registry.get("assistant.tokens").tag("type", "output").counter().count()).isEqualTo(300);
        assertThat(registry.get("assistant.cost.usd").counter().count()).isCloseTo(0.00121, within(1e-9));
        assertThat(registry.getMeters()).noneMatch(meter ->
                meter.getId().toString().contains(user.toString()) || meter.getId().toString().contains(usage.toString()));
    }

    @Test
    @DisplayName("Grafana cuenta el mismo dinero que frena el asistente")
    void publishesReservedCostOfFailures() {
        var registry = new SimpleMeterRegistry();
        var ledger = new MeteredUsageLedger(mock(UsageLedger.class), registry,
                new ModelPrices(new BigDecimal("0.20"), new BigDecimal("0.30"), new BigDecimal("2.50")));

        ledger.close(UUID.randomUUID(), new UsageReport(Route.MODEL, UsageOutcome.FAILED, 0, 0, 0));

        assertThat(registry.get("assistant.cost.usd").counter().count()).isCloseTo(0.01, within(1e-9));
    }
}
