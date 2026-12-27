package com.sebas.globalest.media.domain.port.in;

import java.io.IOException;

/**
 * Qué es: una foto que llega de fuera y que todavía no se ha leído.
 *
 * <p>Para qué sirve: permite mirar cuánto ocupa y esperar turno antes de cargarla en memoria.
 */
public interface PhotoSource {
    long size();

    byte[] read() throws IOException;
}
