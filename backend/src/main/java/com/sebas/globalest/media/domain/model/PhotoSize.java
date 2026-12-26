package com.sebas.globalest.media.domain.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * Qué es: los tamaños reducidos de una foto.
 *
 * <p>Para qué sirve: el mapa y las listas enseñan muchas fotos pequeñas; bajarse la original (hasta
 * 5 MB) para cada una sería lento y caro.
 *
 * <p>Por dentro: se piden con "?size=mini" o "?size=media" sobre la dirección de siempre. Cada copia se
 * guarda junto a la original como "id-mini.jpg".
 */
public enum PhotoSize {
    /** Cuadrada, para pines del mapa y filas de una lista. */
    MINI(256),
    /** Entera, para tarjetas grandes y la galería del móvil. */
    MEDIA(1200);

    private final int pixels;

    PhotoSize(int pixels) {
        this.pixels = pixels;
    }

    public int pixels() {
        return pixels;
    }

    /** "0193….png" pasa a ser "0193…-mini.jpg". */
    public String filenameFor(String original) {
        return original.substring(0, original.lastIndexOf('.')) + "-" + name().toLowerCase() + ".jpg";
    }

    public static Optional<PhotoSize> parse(String raw) {
        return Arrays.stream(values()).filter(size -> size.name().equalsIgnoreCase(raw)).findFirst();
    }
}
