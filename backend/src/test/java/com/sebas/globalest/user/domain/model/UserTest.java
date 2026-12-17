package com.sebas.globalest.user.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserTest {

    @Test
    @DisplayName("Debe permitir cambiar el email del usuario")
    void shouldChangeUserEmail() {
        var user = UserTestDataBuilder.aUser().build();

        user.changeEmail("nuevo@globalest.com");

        assertThat(user.getEmail()).isEqualTo(new Email("nuevo@globalest.com"));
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
        int initialHashCode = user.hashCode();

        user.changeEmail("nuevo@globalest.com");

        assertThat(user).isEqualTo(sameIdUser);
        assertThat(user.hashCode()).isEqualTo(initialHashCode);
        assertThat(user.hashCode()).isEqualTo(sameIdUser.hashCode());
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
                Arguments.of("role nulo", UserTestDataBuilder.aUser().withRole(null))
        );
    }
}
