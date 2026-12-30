package com.sebas.globalest.assistant.infrastructure.adapter.out.gemini;

import com.sebas.globalest.assistant.domain.exception.AssistantUnavailableException;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.ConnectException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.time.Duration;

/**
 * Qué es: la conexión con la API de Gemini.
 *
 * <p>Para qué sirve: envía JSON, recibe JSON y convierte cualquier fallo en «no disponible».
 *
 * <p>Por dentro: los errores no guardan su causa. El original podría llevar la frase del viajero, y
 * acabaría en el log. La clave va en una cabecera porque las direcciones sí suelen quedar registradas.
 */
public class GeminiClient {

    public static final String DEFAULT_URL = "https://generativelanguage.googleapis.com/v1beta";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final String baseUrl;
    private final String apiKey;
    private final JsonMapper jsonMapper;

    public GeminiClient(String baseUrl, String apiKey, JsonMapper jsonMapper) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.jsonMapper = jsonMapper;
    }

    JsonNode post(String model, String action, Object body, Duration timeout) {
        var requestFactory = new JdkClientHttpRequestFactory(http);
        requestFactory.setReadTimeout(timeout);
        try {
            byte[] answer = RestClient.builder().requestFactory(requestFactory).build()
                    .post()
                    .uri(baseUrl + "/models/{model}:{action}", model, action)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(jsonMapper.writeValueAsBytes(body))
                    .retrieve()
                    .body(byte[].class);
            return jsonMapper.readTree(answer == null ? new byte[0] : answer);
        } catch (RestClientResponseException ex) {
            throw new AssistantUnavailableException("Gemini respondió " + ex.getStatusCode().value() + " a " + action, false);
        } catch (IllegalArgumentException _) {
            // Java pone la cabecera entera, con la clave, en el mensaje de este error: no se copia.
            throw new AssistantUnavailableException("No se pudo preparar la petición a Gemini: revisa la clave", false);
        } catch (RestClientException | JacksonException ex) {
            throw new AssistantUnavailableException("Gemini no dio una respuesta válida a " + action
                    + " (" + ex.getClass().getSimpleName() + ")", !neverArrived(ex));
        }
    }

    private static boolean neverArrived(Exception ex) {
        return ex.getCause() instanceof ConnectException || ex.getCause() instanceof HttpConnectTimeoutException;
    }

    /**
     * Los tokens que dice Google o, si no los dice, uno por cada cuatro caracteres.
     */
    static int tokens(JsonNode count, int characters) {
        return count.isNumber() ? count.asInt() : Math.ceilDiv(characters, 4);
    }
}
