package com.sebas.globalest.assistant.domain.port.out;

import com.sebas.globalest.assistant.domain.model.EmbeddingInput;
import com.sebas.globalest.assistant.domain.model.Embeddings;

import java.util.List;

/**
 * Qué es: el puerto que convierte textos en vectores.
 *
 * <p>Para qué sirve: detrás puede haber Google, otra API o un modelo abierto en local. Si se cambia de
 * modelo hay que calcular otra vez todos los vectores: los de dos modelos no se pueden comparar.
 */
public interface TextEmbedder {

    /**
     * Devuelve un vector por texto, en el mismo orden. Lanza AssistantUnavailableException si no puede.
     */
    Embeddings embed(List<EmbeddingInput> inputs);
}
