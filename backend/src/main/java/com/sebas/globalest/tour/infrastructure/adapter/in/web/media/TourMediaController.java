package com.sebas.globalest.tour.infrastructure.adapter.in.web.media;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.InvalidImageException;
import com.sebas.globalest.tour.domain.port.out.MediaStoragePort;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Qué es: el controlador que recibe y sirve las fotos de los tours.
 *
 * <p>Para qué sirve: subir exige sesión; ver las fotos es público.
 *
 * <p>Por dentro: delega el almacenamiento en {@link MediaStoragePort}, limita las recodificaciones
 * simultáneas con un semáforo (para evitar picos de RAM/OOM con imágenes grandes) y sirve cada archivo
 * en streaming.
 */
@RestController
@RequestMapping("/api/v1/media/tours")
public class TourMediaController {

    // Únicos nombres que se sirven: un id más .png o .jpg. Así nadie puede pedir "../../.env".
    private static final Pattern SAFE_FILENAME = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg)$"
    );
    private static final int MAX_CONCURRENT_SANITIZATIONS = 4;
    private static final long SANITIZE_ACQUIRE_TIMEOUT_SECONDS = 2L;

    private final MediaStoragePort mediaStoragePort;
    private final Semaphore sanitizeSlots = new Semaphore(MAX_CONCURRENT_SANITIZATIONS);

    public TourMediaController(MediaStoragePort mediaStoragePort) {
        this.mediaStoragePort = mediaStoragePort;
    }

    /**
     * Recibe una imagen, la limpia, la guarda y devuelve su dirección.
     */
    // upload, se nutre de MultipartFile, Semaphore, ImageSanitizer y MediaStoragePort para enviar (ResponseEntity<?>) a -> Clientes HTTP / Frontend (POST /api/v1/media/tours)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> upload(
            @RequestParam(value = "file", required = false) MultipartFile file
    ) {
        if (file == null || file.isEmpty()) {
            throw new InvalidImageException("El archivo de imagen no puede estar vacío.");
        }

        byte[] rawBytes;
        try {
            rawBytes = file.getBytes();
        } catch (IOException ex) {
            throw new InvalidImageException("No se pudo leer el archivo de imagen subido.");
        }

        boolean acquired;
        try {
            acquired = sanitizeSlots.tryAcquire(SANITIZE_ACQUIRE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return processingBusyResponse();
        }
        if (!acquired) {
            return processingBusyResponse();
        }

        ImageSanitizer.SanitizedImage sanitized;
        try {
            sanitized = ImageSanitizer.sanitize(rawBytes);
        } finally {
            sanitizeSlots.release();
        }

        String filename = UuidV7.generate() + "." + sanitized.extension();
        mediaStoragePort.save(filename, sanitized.bytes());

        String url = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/media/tours/")
                .path(filename)
                .toUriString();

        return ResponseEntity
                .created(URI.create(url))
                .body(new UploadedImageResponseDto(
                        url,
                        filename,
                        sanitized.contentType(),
                        sanitized.bytes().length,
                        sanitized.width(),
                        sanitized.height()
                ));
    }

    /**
     * Devuelve una foto guardada en streaming. "nosniff" prohíbe al navegador tratarla como otra cosa,
     * por ejemplo una página web. La caché dura un año porque una foto nunca cambia: si se sube otra,
     * tendrá otro nombre.
     */
    // serve, se nutre de SAFE_FILENAME y MediaStoragePort para enviar (ResponseEntity<Resource>) a -> Clientes HTTP / Frontend (GET /api/v1/media/tours/{filename})
    @GetMapping("/{filename:.+}")
    public ResponseEntity<Resource> serve(@PathVariable String filename) {
        if (filename == null || !SAFE_FILENAME.matcher(filename).matches()) {
            return ResponseEntity.notFound().build();
        }

        Optional<InputStream> streamOpt = mediaStoragePort.openStream(filename);
        if (streamOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        MediaType mediaType = filename.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'")
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000, immutable")
                .body(new InputStreamResource(streamOpt.get()));
    }

    private static ResponseEntity<ProblemDetail> processingBusyResponse() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "El procesamiento de imágenes está saturado. Inténtalo de nuevo en unos segundos."
        );
        problem.setType(URI.create("https://api.globalest.com/errors/media_processing_busy"));
        problem.setTitle("Service Unavailable");
        problem.setProperty("errorCode", "MEDIA_PROCESSING_BUSY");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "2")
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
