package com.sebas.globalest.tour.infrastructure.adapter.in.web.media;

import com.sebas.globalest.media.domain.model.StoredPhoto;
import com.sebas.globalest.media.domain.port.in.PhotoLibraryUseCase;
import com.sebas.globalest.media.infrastructure.adapter.in.web.UploadedPhoto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.regex.Pattern;

/**
 * Qué es: el controlador que recibe las fotos de los tours y sirve todas las fotos guardadas.
 *
 * <p>Para qué sirve: subir exige sesión; ver las fotos es público. Las de perfil se suben en
 * UserController, pero también se sirven desde aquí.
 *
 * <p>Por dentro: PhotoLibraryUseCase limpia, guarda y abre las fotos; aquí solo se traduce a HTTP. Cada
 * archivo se envía en streaming, sin cargarlo entero en memoria.
 */
@RestController
@RequestMapping("/api/v1/media/tours")
public class TourMediaController {

    // Únicos nombres que se sirven: un id más .png o .jpg. Así nadie puede pedir "../../.env".
    private static final Pattern SAFE_FILENAME = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg)$"
    );

    private final PhotoLibraryUseCase photoLibrary;
    private final String publicBaseUrl;

    public TourMediaController(
            PhotoLibraryUseCase photoLibrary,
            @Value("${globalest.media.public-base-url:}") String publicBaseUrl
    ) {
        this.photoLibrary = photoLibrary;
        this.publicBaseUrl = publicBaseUrl == null ? "" : publicBaseUrl.strip().replaceAll("/+$", "");
    }

    /**
     * Recibe una imagen, la limpia, la guarda y devuelve su dirección.
     */
    // upload, se nutre de MultipartFile y PhotoLibraryUseCase para enviar (ResponseEntity<UploadedImageResponseDto>) a -> Clientes HTTP / Frontend (POST /api/v1/media/tours)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadedImageResponseDto> upload(
            @RequestParam(value = "file", required = false) MultipartFile file
    ) {
        StoredPhoto photo = photoLibrary.store(new UploadedPhoto(file));

        // En producción usamos MEDIA_PUBLIC_BASE_URL fijo para impedir envenenamiento de Host/X-Forwarded-Host.
        String url = publicBaseUrl.isEmpty()
                ? ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path("/api/v1/media/tours/")
                        .path(photo.filename())
                        .toUriString()
                : publicBaseUrl + "/api/v1/media/tours/" + photo.filename();

        return ResponseEntity
                .created(URI.create(url))
                .body(new UploadedImageResponseDto(
                        url,
                        photo.filename(),
                        photo.contentType(),
                        photo.sizeBytes(),
                        photo.width(),
                        photo.height()
                ));
    }

    /**
     * Devuelve una foto guardada en streaming. "nosniff" prohíbe al navegador tratarla como otra cosa,
     * por ejemplo una página web. La caché dura un año porque una foto nunca cambia: si se sube otra,
     * tendrá otro nombre.
     *
     * <p>"size" pide una copia reducida (mini o media). Si no existe, porque la foto es antigua o ya era
     * pequeña, se devuelve la original.
     */
    // serve, se nutre de SAFE_FILENAME y PhotoLibraryUseCase para enviar (ResponseEntity<Resource>) a -> Clientes HTTP / Frontend (GET /api/v1/media/tours/{filename})
    @GetMapping("/{filename:.+}")
    public ResponseEntity<Resource> serve(
            @PathVariable String filename,
            @RequestParam(required = false) String size
    ) {
        if (filename == null || !SAFE_FILENAME.matcher(filename).matches()) {
            return ResponseEntity.notFound().build();
        }
        return photoLibrary.open(filename, size)
                .map(photo -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(photo.contentType()))
                        .header("X-Content-Type-Options", "nosniff")
                        .header("Content-Security-Policy", "default-src 'none'")
                        .header(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000, immutable")
                        .<Resource>body(new InputStreamResource(photo.content())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
