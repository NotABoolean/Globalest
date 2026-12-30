package com.sebas.globalest.assistant.domain.exception;

/**
 * Qué es: el aviso de que la IA no responde o responde algo que no se entiende.
 *
 * <p>Por dentro: el detalle es para el log. Nunca lleva la frase del viajero ni la clave.
 */
public class AssistantUnavailableException extends RuntimeException {

    public static final String PUBLIC_MESSAGE =
            "El asistente no está disponible ahora mismo. Prueba con el buscador.";

    private final boolean mayHaveCost;

    public AssistantUnavailableException(String detail, boolean mayHaveCost) {
        super(detail);
        this.mayHaveCost = mayHaveCost;
    }

    /**
     * Falso si el proveedor rechazó la petición o ni siquiera llegó: eso no se cobra. Verdadero si se cortó a
     * medias o la respuesta no se entiende.
     */
    public boolean mayHaveCost() {
        return mayHaveCost;
    }
}
