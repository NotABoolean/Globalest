package com.sebas.globalest.assistant.domain.exception;

/**
 * Qué es: el aviso de que la IA no responde o responde algo que no se entiende.
 *
 * <p>Por dentro: el detalle es para el log. Nunca lleva la frase del viajero ni la clave.
 */
public class AssistantUnavailableException extends RuntimeException {

    public static final String PUBLIC_MESSAGE =
            "El asistente no está disponible ahora mismo. Prueba con el buscador.";

    public AssistantUnavailableException(String detail) {
        super(detail);
    }
}
