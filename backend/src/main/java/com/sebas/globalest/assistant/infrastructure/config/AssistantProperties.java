package com.sebas.globalest.assistant.infrastructure.config;

import com.sebas.globalest.assistant.infrastructure.adapter.out.gemini.GeminiClient;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;

/**
 * Qué es: los ajustes del asistente, de globalest.assistant en application.properties.
 *
 * <p>Para qué sirve: cambiar de modelo, de precio o de límite no obliga a tocar código. El que crea
 * vectores y el que elige se configuran por separado, por si un día vienen de sitios distintos.
 *
 * <p>Por dentro: si falta la clave o el proveedor no existe, la aplicación no arranca.
 */
@ConfigurationProperties(prefix = "globalest.assistant")
public record AssistantProperties(
        @DefaultValue("0") double minSimilarity,
        @DefaultValue Limits limits,
        @DefaultValue Embedding embedding,
        @DefaultValue Picker picker
) {

    public record Limits(
            @DefaultValue("20") int perUserPerDay,
            @DefaultValue("200") int perDay,
            @DefaultValue("5") BigDecimal usdPerMonth
    ) {
    }

    public record Embedding(
            @DefaultValue("gemini") String provider,
            @DefaultValue(GeminiClient.DEFAULT_URL) String baseUrl,
            @DefaultValue("") String apiKey,
            @DefaultValue("gemini-embedding-2") String model,
            @DefaultValue("0.20") BigDecimal usdPerMillion
    ) {
        public Embedding {
            apiKey = cleanKey(provider, apiKey);
        }
    }

    public record Picker(
            @DefaultValue("gemini") String provider,
            @DefaultValue(GeminiClient.DEFAULT_URL) String baseUrl,
            @DefaultValue("") String apiKey,
            @DefaultValue("gemini-3.5-flash-lite") String model,
            @DefaultValue("0.30") BigDecimal usdPerMillionInput,
            @DefaultValue("2.50") BigDecimal usdPerMillionOutput
    ) {
        public Picker {
            apiKey = cleanKey(provider, apiKey);
        }
    }

    private static String cleanKey(String provider, String apiKey) {
        if (!"gemini".equals(provider)) {
            throw new IllegalArgumentException("El asistente no conoce el proveedor «" + provider + "». Solo existe gemini.");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("El asistente está encendido y falta GEMINI_API_KEY.");
        }
        String key = apiKey.strip();
        // Sin enseñarla: este mensaje acaba en el log.
        if (!key.chars().allMatch(c -> c > 0x20 && c < 0x7F)) {
            throw new IllegalArgumentException("GEMINI_API_KEY tiene caracteres raros. Vuelve a copiarla.");
        }
        return key;
    }
}
