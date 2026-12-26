package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.User;

import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: lo que el dominio necesita para guardar y buscar usuarios.
 *
 * <p>Para qué sirve: el dominio dice "necesito guardar un usuario" sin saber que detrás hay
 * PostgreSQL.
 *
 * <p>Por dentro: la implementa UserPostgresAdapter.
 */
public interface UserRepository {
    Optional<User> findByEmail(Email email);
    Optional<User> findByUsernameIgnoreCase(String username);
    Optional<User> findById(UUID id);
    /**
     * Guarda el usuario. Lanza DuplicateEmailException, DuplicateUsernameException o
     * DuplicateCompanyNameException si ese dato ya pertenece a otra cuenta.
     */
    User save(User user);

    /**
     * Cambia los datos de un usuario que ya existe. Lanza UserNotFoundException si no está, y las mismas
     * excepciones "Duplicate..." que save.
     */
    User update(User user);
}
