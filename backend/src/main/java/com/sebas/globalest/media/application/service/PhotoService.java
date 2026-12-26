package com.sebas.globalest.media.application.service;

import com.sebas.globalest.media.application.image.ImageSanitizer;
import com.sebas.globalest.media.domain.exception.InvalidImageException;
import com.sebas.globalest.media.domain.exception.MediaProcessingBusyException;
import com.sebas.globalest.media.domain.model.PhotoSize;
import com.sebas.globalest.media.domain.model.StoredPhoto;
import com.sebas.globalest.media.domain.port.in.PhotoLibraryUseCase;
import com.sebas.globalest.media.domain.port.in.PhotoSource;
import com.sebas.globalest.media.domain.port.out.MediaStoragePort;
import com.sebas.globalest.shared.domain.UuidV7;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Qué es: el servicio que guarda, abre y borra las fotos de la aplicación.
 *
 * <p>Para qué sirve: toda foto pasa por aquí, sea de un tour o de un perfil, así que no hay forma de
 * guardar una sin limpiarla.
 *
 * <p>Por dentro: limpia la imagen con ImageSanitizer y la guarda con MediaStoragePort. Un semáforo limita
 * cuántas se procesan a la vez, para que unas cuantas fotos grandes no agoten la memoria.
 */
@Service
public class PhotoService implements PhotoLibraryUseCase {

    private static final long ACQUIRE_TIMEOUT_SECONDS = 2L;

    private final MediaStoragePort storage;
    private final Semaphore slots;

    public PhotoService(
            MediaStoragePort storage,
            @Value("${globalest.media.max-concurrent-sanitizations:4}") int maxConcurrentSanitizations
    ) {
        this.storage = storage;
        this.slots = new Semaphore(Math.max(1, maxConcurrentSanitizations));
    }

    // store, se nutre de PhotoSource, Semaphore, ImageSanitizer y MediaStoragePort para enviar (StoredPhoto) a -> TourMediaController y ProfilePhotoService
    @Override
    public StoredPhoto store(PhotoSource source) {
        if (source == null || source.size() == 0) {
            throw new InvalidImageException("El archivo de imagen no puede estar vacío.");
        }
        if (source.size() > ImageSanitizer.MAX_BYTES) {
            throw new InvalidImageException("La imagen supera el tamaño máximo permitido de 5 MB.");
        }

        ImageSanitizer.SanitizedImage sanitized = sanitizeInTurn(source);
        String filename = UuidV7.generate() + "." + sanitized.extension();
        // Si falla guardar una copia o la original, limpiamos lo ya escrito para no dejar huérfanas.
        List<String> written = new ArrayList<>();
        try {
            for (var entry : sanitized.reduced().entrySet()) {
                String reducedName = entry.getKey().filenameFor(filename);
                storage.save(reducedName, entry.getValue());
                written.add(reducedName);
            }
            storage.save(filename, sanitized.bytes());
        } catch (RuntimeException ex) {
            written.forEach(storage::delete);
            throw ex;
        }
        return new StoredPhoto(
                filename, sanitized.contentType(), sanitized.bytes().length, sanitized.width(), sanitized.height()
        );
    }

    // open, se nutre de PhotoSize y MediaStoragePort para enviar (Optional<OpenPhoto>) a -> TourMediaController
    @Override
    public Optional<OpenPhoto> open(String filename, String size) {
        String served = PhotoSize.parse(size).map(photoSize -> photoSize.filenameFor(filename)).orElse(filename);
        Optional<InputStream> content = storage.openStream(served);
        // Las fotos antiguas y las que ya eran pequeñas no tienen copia reducida.
        if (content.isEmpty() && !served.equals(filename)) {
            served = filename;
            content = storage.openStream(filename);
        }
        String contentType = served.endsWith(".png") ? "image/png" : "image/jpeg";
        return content.map(stream -> new OpenPhoto(stream, contentType));
    }

    // delete, se nutre de PhotoSize y MediaStoragePort para enviar (void) a -> ProfilePhotoService
    @Override
    public void delete(String filename) {
        for (PhotoSize size : PhotoSize.values()) {
            storage.delete(size.filenameFor(filename));
        }
        storage.delete(filename);
    }

    /**
     * Espera turno antes de cargar los bytes en memoria. Si no hay sitio en dos segundos, avisa.
     */
    private ImageSanitizer.SanitizedImage sanitizeInTurn(PhotoSource source) {
        try {
            if (!slots.tryAcquire(ACQUIRE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new MediaProcessingBusyException();
            }
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            throw new MediaProcessingBusyException();
        }
        try {
            return ImageSanitizer.sanitize(source.read());
        } catch (IOException _) {
            throw new InvalidImageException("No se pudo leer el archivo de imagen subido.");
        } finally {
            slots.release();
        }
    }
}
