package com.sebas.globalest.assistant.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ModelPricesTest {

    private final ModelPrices prices =
            new ModelPrices(new BigDecimal("0.20"), new BigDecimal("0.30"), new BigDecimal("2.50"));

    @Test
    @DisplayName("Calcula el coste con los precios por millón de tokens")
    void computesCost() {
        assertThat(prices.cost(new UsageReport(Route.MODEL, UsageOutcome.OK, 0, 1500, 300)))
                .isEqualTo(new BigDecimal("0.00120000"));
        assertThat(prices.cost(new UsageReport(Route.NOTHING, UsageOutcome.EMPTY, 1_000_000, 0, 0)))
                .isEqualTo(new BigDecimal("0.20000000"));
    }

    @Test
    @DisplayName("Un fallo dudoso se cobra como mínimo lo reservado; un rechazo claro, solo lo gastado")
    void chargesFailures() {
        assertThat(prices.charge(new UsageReport(Route.MODEL, UsageOutcome.FAILED, 100, 0, 0))).isEqualByComparingTo("0.01");
        assertThat(prices.charge(new UsageReport(Route.MODEL, UsageOutcome.REJECTED, 100, 0, 0))).isEqualByComparingTo("0.00002");
        assertThat(prices.charge(new UsageReport(Route.MODEL, UsageOutcome.OK, 100, 0, 0))).isEqualByComparingTo("0.00002");
    }
}
