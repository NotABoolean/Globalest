package com.sebas.globalest.assistant.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Qué es: lo que cobra el proveedor, en dólares por millón de tokens.
 *
 * <p>Para qué sirve: convierte tokens en dinero. Es una estimación: con la cuota gratis dice lo que habría
 * costado.
 */
public record ModelPrices(BigDecimal embedding, BigDecimal input, BigDecimal output) {

    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);
    /** Lo que se aparta por consulta hasta saber su precio. Una normal cuesta unas ocho veces menos. */
    public static final BigDecimal RESERVED_USD = new BigDecimal("0.01");

    /**
     * Lo que se apunta. Tras un fallo dudoso se queda, como mínimo, la reserva: mejor contar de más.
     */
    public BigDecimal charge(UsageReport report) {
        BigDecimal cost = cost(report);
        return report.outcome() == UsageOutcome.FAILED ? cost.max(RESERVED_USD) : cost;
    }

    public BigDecimal cost(UsageReport report) {
        return embedding.multiply(BigDecimal.valueOf(report.embeddingTokens()))
                .add(input.multiply(BigDecimal.valueOf(report.inputTokens())))
                .add(output.multiply(BigDecimal.valueOf(report.outputTokens())))
                .divide(MILLION, 8, RoundingMode.HALF_UP);
    }
}
