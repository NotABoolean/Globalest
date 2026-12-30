package com.sebas.globalest.assistant.domain.exception;

/**
 * Qué es: el aviso de que no quedan consultas, por persona, por día o por dinero.
 */
public class AssistantLimitException extends RuntimeException {

    public enum Scope {
        PERSONAL("Has usado todas tus consultas de hoy. Prueba con el buscador."),
        DAILY("El asistente ha llegado a su límite de hoy. Prueba con el buscador."),
        MONTHLY_BUDGET("El asistente está en pausa este mes. Prueba con el buscador.");

        private final String message;

        Scope(String message) {
            this.message = message;
        }
    }

    private final Scope scope;

    public AssistantLimitException(Scope scope) {
        super(scope.message);
        this.scope = scope;
    }

    public Scope scope() {
        return scope;
    }
}
