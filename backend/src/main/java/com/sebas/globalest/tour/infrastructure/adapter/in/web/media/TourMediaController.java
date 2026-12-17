package com.sebas.globalest.tour.infrastructure.adapter.in.web.media;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.exception.InvalidImageException;
import org.springframework.beans.factory.annotation.Value;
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

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/v1/media/tours")
public class TourMediaController {

    private static final Pattern SAFE_FILENAME = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg)$"
    );

    private final Path uploadRoot;

    public TourMediaController(@Value("${globalest.media.upload-dir:uploads/tour-images}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    // upload, se nutre de MultipartFile e ImageSanitizer para enviar (ResponseEntity<UploadedImageResponseDto>) a -> Clientes HTTP / Frontend (POST /api/v1/media/tours)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadedImageResponseDto> upload(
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

        ImageSanitizer.SanitizedImage sanitized = ImageSanitizer.sanitize(rawBytes);
        String filename = UuidV7.generate() + "." + sanitized.extension();

        try {
            Files.createDirectories(uploadRoot);
            Path target = uploadRoot.resolve(filename).normalize();
            if (!target.startsWith(uploadRoot)) {
                throw new InvalidImageException("Ruta de destino no válida.");
            }
            Files.write(target, sanitized.bytes(), StandardOpenOption.CREATE_NEW);
        } catch (InvalidImageException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo almacenar la imagen saneada.", ex);
        }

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

    // serve, se nutre de SAFE_FILENAME y uploadRoot para enviar (ResponseEntity<byte[]>) a -> Clientes HTTP / Frontend (GET /api/v1/media/tours/{filename})
    @GetMapping("/{filename:.+}")
    public ResponseEntity<byte[]> serve(@PathVariable String filename) {
        if (filename == null || !SAFE_FILENAME.matcher(filename).matches()) {
            return ResponseEntity.notFound().build();
        }

        Path target = uploadRoot.resolve(filename).normalize();
        if (!target.startsWith(uploadRoot) || !Files.isRegularFile(target)) {
            return ResponseEntity.notFound().build();
        }

        byte[] bytes;
        try {
            bytes = Files.readAllBytes(target);
        } catch (IOException ex) {
            return ResponseEntity.notFound().build();
        }

        MediaType mediaType = filename.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'")
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000, immutable")
                .body(bytes);
    }
}
