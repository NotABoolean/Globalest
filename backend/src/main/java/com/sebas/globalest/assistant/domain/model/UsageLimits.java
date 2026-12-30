package com.sebas.globalest.assistant.domain.model;

import java.math.BigDecimal;

/**
 * Qué es: lo máximo que se puede usar el asistente, por persona y día, entre todos al día y en dólares al mes.
 */
public record UsageLimits(int perUserPerDay, int perDay, BigDecimal usdPerMonth) {
}
