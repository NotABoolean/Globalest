package com.sebas.globalest.media.infrastructure.adapter.out.storage;

import com.sebas.globalest.media.domain.exception.InvalidImageException;
import com.sebas.globalest.media.domain.port.out.MediaStoragePort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Optional;

/**
 * Qué es: el adaptador de almacenamiento de imágenes en disco local.
 *
 * <p>Para qué sirve: guarda las copias limpias generadas por ImageSanitizer y las abre en modo
 * streaming para no cargar el archivo entero en la memoria RAM de la JVM.
 *
 * <p>Por dentro: normaliza cada ruta y verifica que siga dentro de {@code uploadRoot} como defensa
 * adicional frente a path traversal.
 */
@Component
public class LocalDiskMediaStorageAdapter implements MediaStoragePort {

    private final Path uploadRoot;

    public LocalDiskMediaStorageAdapter(@Value("${globalest.media.upload-dir:uploads/tour-images}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public void save(String filename, byte[] sanitizedBytes) {
        try {
            Files.createDirectories(uploadRoot);
            Path target = resolveSafe(filename);
            Files.write(target, sanitizedBytes, StandardOpenOption.CREATE_NEW);
        } catch (InvalidImageException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo almacenar la imagen saneada.", ex);
        }
    }

    @Override
    public Optional<InputStream> openStream(String filename) {
        Path target = resolveSafe(filename);
        if (!Files.isRegularFile(target)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.newInputStream(target));
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    @Override
    public void delete(String filename) {
        try {
            Files.deleteIfExists(resolveSafe(filename));
        } catch (IOException _) {
            // Limpieza de mejor esfuerzo ante un fallo de escritura previo.
        }
    }

    private Path resolveSafe(String filename) {
        Path target = uploadRoot.resolve(filename).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new InvalidImageException("Ruta de destino no válida.");
        }
        return target;
    }
}
