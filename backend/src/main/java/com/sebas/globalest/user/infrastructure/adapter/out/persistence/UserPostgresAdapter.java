package com.sebas.globalest.user.infrastructure.adapter.out.persistence;

import com.sebas.globalest.shared.infrastructure.persistence.ConstraintViolationTranslator;
import com.sebas.globalest.user.domain.exception.DuplicateCompanyNameException;
import com.sebas.globalest.user.domain.exception.DuplicateEmailException;
import com.sebas.globalest.user.domain.exception.DuplicateUsernameException;
import com.sebas.globalest.user.domain.exception.UserNotFoundException;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import com.sebas.globalest.user.infrastructure.adapter.out.persistence.entity.UserJpaEntity;
import com.sebas.globalest.user.infrastructure.adapter.out.persistence.mapper.UserPersistenceMapper;
import com.sebas.globalest.user.infrastructure.adapter.out.persistence.repository.SpringDataUserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: la pieza que guarda y busca usuarios en PostgreSQL.
 *
 * <p>Para qué sirve: cumple lo que pide UserRepository, de modo que el dominio no sabe nada de la base
 * de datos.
 *
 * <p>Por dentro: convierte entre User (dominio) y UserJpaEntity (tabla), y traduce los errores de
 * PostgreSQL a excepciones que el resto del programa entiende.
 */
@Repository
public class UserPostgresAdapter implements UserRepository {

    // Nombres de las restricciones UNIQUE de la tabla users. Deben coincidir con los de las
    // migraciones: por ellos sabemos qué dato estaba repetido.
    /** Un número cualquiera, solo nuestro: identifica el turno para cerrar cuentas. */
    private static final long ACCOUNT_CLOSURE_LOCK = 7_301_202_612L;
    private static final String UK_USERS_EMAIL = "uk_users_email";
    private static final String UK_USERS_USERNAME = "uk_users_username";
    private static final String UK_USERS_COMPANY_NAME = "uk_users_company_name";

    private final SpringDataUserRepository springDataUserRepository;
    private final EntityManager entityManager;

    public UserPostgresAdapter(SpringDataUserRepository springDataUserRepository, EntityManager entityManager) {
        this.springDataUserRepository = springDataUserRepository;
        this.entityManager = entityManager;
    }

    // findByEmail, se nutre de Email, SpringDataUserRepository y UserPersistenceMapper para enviar (Optional<User>) a -> LoginService (vía UserRepository)
    @Override
    public Optional<User> findByEmail(Email email) {
        return springDataUserRepository.findByEmail(email.value())
                .map(UserPersistenceMapper::toDomain);
    }

    // findByUsernameIgnoreCase, se nutre de String, SpringDataUserRepository y UserPersistenceMapper para enviar (Optional<User>) a -> LoginService (vía UserRepository)
    @Override
    public Optional<User> findByUsernameIgnoreCase(String username) {
        return springDataUserRepository.findByUsernameIgnoreCase(username)
                .map(UserPersistenceMapper::toDomain);
    }

    // findById, se nutre de UUID, SpringDataUserRepository y UserPersistenceMapper para enviar (Optional<User>) a -> GetUserProfileService y RefreshTokenService (vía UserRepository)
    @Override
    public Optional<User> findById(UUID id) {
        return springDataUserRepository.findById(id)
                .map(UserPersistenceMapper::toDomain);
    }

    // save, se nutre de User, UserPersistenceMapper y SpringDataUserRepository para enviar (User) a -> RegisterUserService (vía UserRepository)
    @Override
    @Transactional
    public User save(User user) {
        return saveNow(UserPersistenceMapper.toEntity(user), user);
    }

    // update, se nutre de User, UserPersistenceMapper y SpringDataUserRepository para enviar (User) a -> UpdateProfileService, ChangePasswordService y ProfilePhotoService (vía UserRepository)
    @Override
    @Transactional
    public User update(User user) {
        UserJpaEntity stored = springDataUserRepository.findById(user.getId())
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado."));
        stored.copyEditableFrom(UserPersistenceMapper.toEntity(user));
        return saveNow(stored, user);
    }

    @Override
    @Transactional
    public void lockForDeletion(UUID id) {
        // Las cuentas se cierran de una en una. Si dos autores con reservas el uno en el tour del otro cerraran a la
        // vez, cada uno esperaría a las reservas del otro y PostgreSQL cortaría a uno de los dos.
        entityManager.createNativeQuery("SELECT CAST(pg_advisory_xact_lock(" + ACCOUNT_CLOSURE_LOCK + ") AS text)")
                .getSingleResult();
        List<?> rows = entityManager.createNativeQuery("SELECT id FROM users WHERE id = :id FOR UPDATE")
                .setParameter("id", id)
                .getResultList();
        if (rows.isEmpty()) {
            throw new UserNotFoundException("Usuario no encontrado.");
        }
    }

    // delete, se nutre de EntityManager para enviar (Optional<String>) a -> DeleteAccountService (vía UserRepository)
    @Override
    @Transactional
    public Optional<String> delete(UUID id) {
        // Lo que pasa con sus reservas, reseñas y tours lo deciden las claves foráneas (migración V15).
        List<?> photos = entityManager
                .createNativeQuery("SELECT photo FROM users WHERE id = :id AND photo IS NOT NULL")
                .setParameter("id", id)
                .getResultList();
        entityManager.createNativeQuery("DELETE FROM users WHERE id = :id")
                .setParameter("id", id)
                .executeUpdate();
        return photos.stream().map(String.class::cast).findFirst();
    }

    private User saveNow(UserJpaEntity entity, User user) {
        try {
            // saveAndFlush manda el cambio ahora mismo. Con save a secas, el error de "repetido"
            // podría saltar más tarde, fuera de este try.
            return UserPersistenceMapper.toDomain(springDataUserRepository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException ex) {
            throw ConstraintViolationTranslator.translate(ex, Map.of(
                    UK_USERS_EMAIL, () -> new DuplicateEmailException(
                            "Ya existe un usuario registrado con el correo: " + user.getEmail().value()
                    ),
                    UK_USERS_USERNAME, () -> new DuplicateUsernameException(
                            "Ya existe un usuario registrado con el nombre de usuario: " + user.getUsername()
                    ),
                    UK_USERS_COMPANY_NAME, () -> new DuplicateCompanyNameException(
                            "Ya existe una empresa registrada con el nombre: " + user.getCompanyName()
                    )
            ));
        }
    }
}
