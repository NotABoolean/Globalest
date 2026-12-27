package com.sebas.globalest.user.domain.port.out;

import java.util.List;
import java.util.UUID;

/**
 * Qué es: lo que una cuenta necesita de los tours cuando se elimina.
 *
 * <p>Para qué sirve: los tours ya dependen de los usuarios. Si los usuarios dependieran también de los
 * tours habría un ciclo; así, el usuario solo dice lo que necesita y no sabe quién lo hace.
 *
 * <p>Por dentro: la implementa DeleteAuthorToursService, en el módulo de tours.
 */
public interface UserToursPort {
    /**
     * Retira todos los tours de esa persona, cancela sus reservas próximas y olvida su historial.
     *
     * @return los archivos de fotos que ya no usa nadie. Hay que borrarlos cuando el cambio esté guardado.
     */
    List<String> removeAllOf(UUID userId);
}
