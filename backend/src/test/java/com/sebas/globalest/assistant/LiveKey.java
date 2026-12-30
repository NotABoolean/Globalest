package com.sebas.globalest.assistant;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Lee la clave de Google del entorno o del archivo .env del proyecto, solo para las pruebas reales.
 */
public final class LiveKey {

    private LiveKey() {
    }

    public static String read() {
        String key = System.getenv("GEMINI_API_KEY");
        Path env = Path.of("..", ".env");
        if ((key == null || key.isBlank()) && Files.exists(env)) {
            Properties properties = new Properties();
            try (InputStream input = Files.newInputStream(env)) {
                properties.load(input);
            } catch (IOException ex) {
                throw new IllegalStateException("No se puede leer .env", ex);
            }
            key = properties.getProperty("GEMINI_API_KEY");
        }
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("Falta GEMINI_API_KEY en .env");
        }
        return key.strip();
    }
}
