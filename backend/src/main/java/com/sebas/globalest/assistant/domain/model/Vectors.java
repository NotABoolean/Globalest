package com.sebas.globalest.assistant.domain.model;

/**
 * Qué es: la cuenta que dice cuánto se parecen dos textos convertidos en números.
 *
 * <p>Para qué sirve: un modelo coloca cada texto como una flecha. Si dos apuntan al mismo sitio, hablan de
 * lo mismo aunque no compartan palabras.
 *
 * <p>Por dentro: es el coseno del ángulo. 1 es la misma dirección y 0, nada que ver.
 */
public final class Vectors {

    private Vectors() {
    }

    public static double similarity(float[] a, float[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("Los vectores vienen de modelos distintos.");
        }
        double dot = 0;
        double sizeA = 0;
        double sizeB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            sizeA += (double) a[i] * a[i];
            sizeB += (double) b[i] * b[i];
        }
        return sizeA == 0 || sizeB == 0 ? 0 : dot / Math.sqrt(sizeA * sizeB);
    }
}
