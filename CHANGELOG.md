# Changelog

## 2026-12-17 — Rama `feat/user-registration`

### Dominio y puertos de usuario
- **Archivos:** `Password.java`, `PasswordHash.java`, `User.java`, `DuplicateEmailException.java`, `DuplicateUsernameException.java`, `RegisterUserCommand.java`, `RegisterUserUseCase.java`, `PasswordHasher.java`, `UserTestDataBuilder.java`, `UserTest.java`, `PasswordTest.java`
- **Por qué:** Separar la contraseña en claro (`Password`, siguiendo NIST SP 800-63B-4) del hash persistido (`PasswordHash`) para evitar filtraciones por tipos, corregir `equals`/`hashCode` en `User` basándolo en su `id`, abrir los constructores de las excepciones de duplicado y definir los puertos de entrada (`RegisterUserUseCase`) y salida (`PasswordHasher`) manteniendo el dominio 100% puro.

### Migración Flyway y persistencia JPA de usuario
- **Archivos:** `V2__create_users_table.sql`, `application.properties`, `UserJpaEntity.java`, `SpringDataUserRepository.java`, `UserPersistenceMapper.java`, `UserPostgresAdapter.java`, `UserPersistenceMapperTest.java`
- **Por qué:** Crear la tabla `users` con restricciones únicas nombradas (`uk_users_email`, `uk_users_username`) y columna `version` para bloqueo optimista y detección de entidades nuevas con `UuidV7`. El adaptador `UserPostgresAdapter` usa `saveAndFlush` para traducir colisiones de unicidad concurrentes directamente a excepciones de dominio (`DuplicateEmailException` / `DuplicateUsernameException`).
