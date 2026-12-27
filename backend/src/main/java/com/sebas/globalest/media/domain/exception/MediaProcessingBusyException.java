package com.sebas.globalest.media.domain.exception;

/**
 * Qué es: el aviso de "hay demasiadas fotos procesándose a la vez".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 503 y sabe que puede volver a intentarlo.
 */
public class MediaProcessingBusyException extends RuntimeException {
    public MediaProcessingBusyException() {
        super("El procesamiento de imágenes está saturado. Inténtalo de nuevo en unos segundos.");
    }
}
