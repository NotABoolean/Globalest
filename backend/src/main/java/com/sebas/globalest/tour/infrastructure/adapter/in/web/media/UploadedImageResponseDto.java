package com.sebas.globalest.tour.infrastructure.adapter.in.web.media;

/**
 * Qué es: el JSON que devolvemos al subir una imagen.
 *
 * <p>Para qué sirve: lo importante es la url, que luego se adjunta al tour.
 */
public record UploadedImageResponseDto(
        String url,
        String filename,
        String contentType,
        long sizeBytes,
        int width,
        int height
) {
}
