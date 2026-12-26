package com.sebas.globalest.media.domain.model;

/**
 * Qué es: los datos de una foto que ya está limpia y guardada.
 *
 * <p>Para qué sirve: quien la ha subido se queda con "filename", que es como se pide después.
 */
public record StoredPhoto(String filename, String contentType, long sizeBytes, int width, int height) {
}
