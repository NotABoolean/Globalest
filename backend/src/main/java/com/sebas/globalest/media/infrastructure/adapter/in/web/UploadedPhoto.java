package com.sebas.globalest.media.infrastructure.adapter.in.web;

import com.sebas.globalest.media.domain.port.in.PhotoSource;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Qué es: una foto subida por HTTP, vista como PhotoSource.
 *
 * <p>Para qué sirve: los casos de uso reciben la foto sin saber que ha llegado en un formulario. Si la
 * petición no traía archivo, cuenta como una foto vacía.
 */
public record UploadedPhoto(MultipartFile file) implements PhotoSource {

    @Override
    public long size() {
        return file == null ? 0 : file.getSize();
    }

    @Override
    public byte[] read() throws IOException {
        return file.getBytes();
    }
}
