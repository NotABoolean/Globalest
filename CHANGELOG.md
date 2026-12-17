# Changelog

## 2026-12-17 — Rama `feat/user-registration`

### Dominio y puertos de usuario
- **Archivos:** `Password.java`, `PasswordHash.java`, `User.java`, `DuplicateEmailException.java`, `DuplicateUsernameException.java`, `RegisterUserCommand.java`, `RegisterUserUseCase.java`, `PasswordHasher.java`, `UserTestDataBuilder.java`, `UserTest.java`, `PasswordTest.java`
- **Por qué:** Separar la contraseña en claro (`Password`, siguiendo NIST SP 800-63B-4) del hash persistido (`PasswordHash`) para evitar filtraciones por tipos, corregir `equals`/`hashCode` en `User` basándolo en su `id`, abrir los constructores de las excepciones de duplicado y definir los puertos de entrada (`RegisterUserUseCase`) y salida (`PasswordHasher`) manteniendo el dominio 100% puro.
