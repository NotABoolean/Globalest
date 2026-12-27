package com.sebas.globalest.user.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserTest {

    private static final Instant LATER = Instant.parse("2026-12-26T10:00:00Z");
    private static final String PHOTO = "0193f0a0-0000-7000-8000-000000000001.jpg";

    @Test
    @DisplayName("Cambiar el perfil conserva lo que no se edita y actualiza la fecha")
    void shouldChangeProfileKeepingTheRest() {
        var user = UserTestDataBuilder.aUser().withPhoto(PHOTO).build();

        var updated = user.withProfile(
                "nuevo", "Ana", "Ruiz", " ", new Email("nuevo@globalest.com"), null, LATER
        );

        assertThat(updated.getUsername()).isEqualTo("nuevo");
        assertThat(updated.getSecondLastName()).isNull();
        assertThat(updated.getEmail()).isEqualTo(new Email("nuevo@globalest.com"));
        assertThat(updated.getPhoto()).isEqualTo(PHOTO);
        assertThat(updated.getPasswordHash()).isEqualTo(user.getPasswordHash());
        assertThat(updated.getCreatedOn()).isEqualTo(user.getCreatedOn());
        assertThat(updated.getUpdatedOn()).isEqualTo(LATER);
    }

    @Test
    @DisplayName("Cambiar el perfil aplica las mismas reglas que el registro")
    void shouldApplyDomainRulesWhenChangingProfile() {
        var traveler = UserTestDataBuilder.aUser().build();
        var company = UserTestDataBuilder.aUser().asCompany("Llama").build();
        var email = new Email("nuevo@globalest.com");

        assertThatThrownBy(() -> traveler.withProfile(" ", "Ana", "Ruiz", null, email, null, LATER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> traveler.withProfile("ana", "Ana", "Ruiz", null, email, "Mi empresa", LATER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> company.withProfile("ana", "Ana", "Ruiz", null, email, null, LATER))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://otra.web/foto.jpg", "../../.env", "foto.jpg", "0193f0a0-0000-7000-8000-000000000001.svg", ""})
    @DisplayName("La foto solo puede ser el nombre de un archivo nuestro")
    void shouldRejectPhotosThatAreNotOurs(String photo) {
        var user = UserTestDataBuilder.aUser().build();

        assertThatThrownBy(() -> user.withPhoto(photo, LATER)).isInstanceOf(IllegalArgumentException.class);
        assertThat(user.withPhoto(PHOTO, LATER).withPhoto(null, LATER).getPhoto()).isNull();
    }

    @Test
    @DisplayName("Debe mantener consistencia de equals y hashCode por id tras cambiar el email")
    void shouldKeepEqualsAndHashCodeConsistentByIdAfterChangeEmail() {
        var user = UserTestDataBuilder.aUser().build();
        var sameIdUser = UserTestDataBuilder.aUser()
                .withId(user.getId())
                .withUsername("otro_username")
                .withEmail(new Email("otro@globalest.com"))
                .build();

        var updated = user.withProfile("ana", "Ana", "Ruiz", null, new Email("nuevo@globalest.com"), null, LATER);

        assertThat(updated).isEqualTo(user).isEqualTo(sameIdUser);
        assertThat(updated.hashCode()).isEqualTo(user.hashCode()).isEqualTo(sameIdUser.hashCode());
    }

    @Test
    @DisplayName("Debe rechazar un usuario con id nulo")
    void shouldRejectNullId() {
        var builder = UserTestDataBuilder.aUser().withId(null);

        assertThatThrownBy(builder::build)
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "Caso inválido: {0}")
    @MethodSource("invalidUserBuilders")
    @DisplayName("Debe rechazar usuarios con campos obligatorios inválidos")
    void shouldRejectInvalidRequiredFields(String description, UserTestDataBuilder invalidBuilder) {
        assertThatThrownBy(invalidBuilder::build)
                .isInstanceOf(IllegalArgumentException.class);
    }

    static Stream<Arguments> invalidUserBuilders() {
        return Stream.of(
                Arguments.of("id nulo", UserTestDataBuilder.aUser().withId(null)),
                Arguments.of("username vacío", UserTestDataBuilder.aUser().withUsername("")),
                Arguments.of("username nulo", UserTestDataBuilder.aUser().withUsername(null)),
                Arguments.of("firstName vacío", UserTestDataBuilder.aUser().withFirstName("")),
                Arguments.of("lastName vacío", UserTestDataBuilder.aUser().withLastName("")),
                Arguments.of("email nulo", UserTestDataBuilder.aUser().withEmail(null)),
                Arguments.of("passwordHash nulo", UserTestDataBuilder.aUser().withPasswordHash(null)),
                Arguments.of("role nulo", UserTestDataBuilder.aUser().withRole(null)),
                Arguments.of("COMPANY sin companyName", UserTestDataBuilder.aUser().withRole(Role.COMPANY)),
                Arguments.of("COMPANY con companyName vacío", UserTestDataBuilder.aUser().asCompany("   ")),
                Arguments.of("COMPANY con companyName solo de caracteres invisibles",
                        UserTestDataBuilder.aUser().asCompany("\u200B\u200B")),
                Arguments.of("COMPANY con companyName demasiado largo",
                        UserTestDataBuilder.aUser().asCompany("x".repeat(User.MAX_COMPANY_NAME_LENGTH + 1))),
                Arguments.of("TRAVELER con companyName", UserTestDataBuilder.aUser().withCompanyName("Acme S.L."))
        );
    }

    @ParameterizedTest(name = "\"{0}\" se guarda como \"{1}\"")
    @MethodSource("companyNameVariants")
    @DisplayName("Las variantes del mismo nombre de empresa deben acabar en un único valor en minúsculas")
    void shouldReduceCompanyNameVariantsToSingleValue(String rawName, String expected) {
        var company = UserTestDataBuilder.aUser().asCompany(rawName).build();

        assertThat(company.getRole()).isEqualTo(Role.COMPANY);
        assertThat(company.getCompanyName()).isEqualTo(expected);
    }

    static Stream<Arguments> companyNameVariants() {
        return Stream.of(
                Arguments.of("llama", "llama"),
                Arguments.of("Llama", "llama"),
                Arguments.of("  LLAMA  ", "llama"),
                Arguments.of("Lla\u200Bma", "llama"), // espacio invisible en medio
                Arguments.of("\uFF2C\uFF4C\uFF41\uFF4D\uFF41", "llama"), // letras de ancho completo
                Arguments.of("Explora \t  Madrid\u00A0S.L.", "explora madrid s.l."),
                Arguments.of("CAFE\u0301 Sur", "caf\u00E9 sur") // e + tilde suelta = é
        );
    }

    @Test
    @DisplayName("Debe rechazar COMPANY sin nombre de empresa con un mensaje explícito")
    void shouldRejectCompanyWithoutCompanyNameWithExplicitMessage() {
        var builder = UserTestDataBuilder.aUser().withRole(Role.COMPANY);

        assertThatThrownBy(builder::build)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nombre de la empresa");
    }

    @Test
    @DisplayName("Un TRAVELER con companyName en blanco se normaliza a null")
    void shouldNormalizeBlankCompanyNameToNullForTraveler() {
        var traveler = UserTestDataBuilder.aUser().withCompanyName("  ").build();

        assertThat(traveler.getCompanyName()).isNull();
    }
}
