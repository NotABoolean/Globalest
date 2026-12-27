package com.sebas.globalest.media.domain.port.in;

import com.sebas.globalest.media.domain.model.StoredPhoto;

import java.io.InputStream;
import java.util.Optional;

/**
 * Qué es: la puerta de entrada para guardar, abrir y borrar fotos.
 *
 * <p>Para qué sirve: los tours y los perfiles suben fotos con las mismas reglas de limpieza y tamaño.
 *
 * <p>Por dentro: la implementa PhotoService.
 */
public interface PhotoLibraryUseCase {

    record OpenPhoto(InputStream content, String contentType) {
    }

    /**
     * Limpia la foto, la guarda con sus copias pequeñas y le pone un nombre nuevo.
     */
    StoredPhoto store(PhotoSource source);

    /**
     * Abre una foto. "size" pide una copia reducida (mini o media); si no existe, abre la original.
     */
    Optional<OpenPhoto> open(String filename, String size);

    /**
     * Borra la foto y sus copias. Si ya no está, no pasa nada.
     */
    void delete(String filename);
}
