package com.sebas.globalest.assistant.domain.model;

/**
 * Qué es: cómo acabó una consulta que gastó IA: con tours, sin ninguno o con un fallo.
 *
 * <p>Por dentro: REJECTED es un fallo que seguro que no se ha cobrado. Con FAILED no se sabe.
 */
public enum UsageOutcome {
    OK, EMPTY, FAILED, REJECTED
}
