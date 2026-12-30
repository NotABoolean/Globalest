package com.sebas.globalest.assistant.domain.port.out;

import com.sebas.globalest.assistant.domain.model.UsageReport;

import java.util.UUID;

/**
 * Qué es: el cuaderno donde se apunta cada consulta que gasta IA.
 *
 * <p>Para qué sirve: pone los límites. Se abre la línea antes de gastar y se cierra con el gasto real.
 */
public interface UsageLedger {

    /**
     * Aparta una consulta. Lanza AssistantLimitException si no queda ninguna.
     */
    UUID open(UUID userId);

    void close(UUID usageId, UsageReport report);

    int remainingToday(UUID userId);
}
