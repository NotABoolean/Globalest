package com.sebas.globalest.review.domain.model;

/**
 * Qué es: lo que se enseña de quien escribe una reseña: su nombre de usuario y su foto.
 *
 * <p>Por dentro: "photo" es el nombre del archivo, o null si no ha puesto ninguna.
 */
public record ReviewAuthor(String username, String photo) {
}
