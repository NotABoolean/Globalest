package com.sebas.globalest.tour.domain.model;

/**
 * Qué es: lo que se enseña de quien publica un tour: su nombre de usuario y su foto.
 *
 * <p>Por dentro: "photo" es el nombre del archivo, o null si no ha puesto ninguna.
 */
public record TourAuthor(String username, String photo) {
}
