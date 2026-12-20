package com.sebas.globalest.tour.domain.port.out;

import java.io.InputStream;
import java.util.Optional;

/**
 * Qué es: el puerto de salida para guardar y leer imágenes saneadas de los tours.
 *
 * <p>Para qué sirve: desacopla el controlador HTTP del almacenamiento concreto (disco local hoy,
 * Cloudflare R2 / S3 / MinIO mañana) para poder escalar horizontalmente sin reescribir la API.
 */
public interface MediaStoragePort {

    void save(String filename, byte[] sanitizedBytes);

    Optional<InputStream> openStream(String filename);
}
