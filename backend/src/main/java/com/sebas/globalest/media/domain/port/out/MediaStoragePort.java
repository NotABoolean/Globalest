package com.sebas.globalest.media.domain.port.out;

import java.io.InputStream;
import java.util.Optional;

/**
 * Qué es: el puerto de salida para guardar y leer fotos saneadas, sean de un tour o de un perfil.
 *
 * <p>Para qué sirve: desacopla el controlador HTTP del almacenamiento concreto (disco local hoy,
 * Cloudflare R2 / S3 / MinIO mañana) para poder escalar horizontalmente sin reescribir la API.
 */
public interface MediaStoragePort {

    void save(String filename, byte[] sanitizedBytes);

    Optional<InputStream> openStream(String filename);

    /** Borra un archivo si existe (se usa para limpiar copias parciales ante un error de guardado). */
    default void delete(String filename) {
    }
}
