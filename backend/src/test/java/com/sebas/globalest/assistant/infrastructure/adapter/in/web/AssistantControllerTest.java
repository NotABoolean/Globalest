package com.sebas.globalest.assistant.infrastructure.adapter.in.web;

import com.sebas.globalest.assistant.domain.exception.AssistantLimitException;
import com.sebas.globalest.assistant.domain.exception.AssistantLimitException.Scope;
import com.sebas.globalest.assistant.domain.exception.AssistantUnavailableException;
import com.sebas.globalest.assistant.domain.model.AssistantAnswer;
import com.sebas.globalest.assistant.domain.model.Recommendation;
import com.sebas.globalest.assistant.domain.model.Route;
import com.sebas.globalest.assistant.domain.model.TravelerWish;
import com.sebas.globalest.assistant.domain.port.in.RecommendToursUseCase;
import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import com.sebas.globalest.tour.domain.model.Tour;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static com.sebas.globalest.assistant.TestTours.tour;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = AssistantController.class, properties = "globalest.assistant.enabled=true")
@Import({SecurityConfig.class, JwtCodecConfig.class, ProblemDetailExceptionHandler.class})
class AssistantControllerTest {

    private static final String PATH = "/api/v1/assistant/recommendations";
    private static final String WISH = "{\"query\":\"algo tranquilo junto al mar\",\"language\":\"es\"}";
    private static final UUID USER = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private JwtProperties jwtProperties;
    @MockitoBean
    private RecommendToursUseCase useCase;

    private MockHttpServletRequestBuilder ask(String body) {
        return post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)
                .header(HttpHeaders.AUTHORIZATION, TestJwt.bearer(jwtEncoder, jwtProperties, USER));
    }

    @Test
    @DisplayName("Sin sesión, 401 en las dos rutas")
    void requiresSession() throws Exception {
        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(WISH)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/assistant/usage")).andExpect(status().isUnauthorized());
        verifyNoInteractions(useCase);
    }

    @Test
    @DisplayName("Devuelve los tours con su precio real, el motivo y la cita")
    void returnsRecommendations() throws Exception {
        Tour sea = tour("Kayak", "Remar por el mar en calma.");
        when(useCase.recommend(USER, TravelerWish.of("algo tranquilo junto al mar", "es"))).thenReturn(new AssistantAnswer(
                Route.MODEL, List.of(new Recommendation(sea, null, "Remar por el mar")), 19));

        mockMvc.perform(ask(WISH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.route").value("MODEL"))
                .andExpect(jsonPath("$.remainingToday").value(19))
                .andExpect(jsonPath("$.recommendations.length()").value(1))
                .andExpect(jsonPath("$.recommendations[0].tour.id").value(sea.getId().toString()))
                .andExpect(jsonPath("$.recommendations[0].tour.name").value("Kayak"))
                .andExpect(jsonPath("$.recommendations[0].tour.price").value(18.0))
                .andExpect(jsonPath("$.recommendations[0].tour.durationMinutes").value(120))
                .andExpect(jsonPath("$.recommendations[0].tour.imageUrls").isArray())
                .andExpect(jsonPath("$.recommendations[0].reason").isEmpty())
                .andExpect(jsonPath("$.recommendations[0].quote").value("Remar por el mar"));
    }

    @Test
    @DisplayName("Sin resultados responde 200 con la lista vacía")
    void returnsEmptyList() throws Exception {
        when(useCase.recommend(any(), any())).thenReturn(new AssistantAnswer(Route.NOTHING, List.of(), 5));

        mockMvc.perform(ask(WISH)).andExpect(status().isOk()).andExpect(jsonPath("$.recommendations").isEmpty());
    }

    @Test
    @DisplayName("Dice cuántas consultas quedan hoy")
    void returnsUsage() throws Exception {
        when(useCase.remainingToday(USER)).thenReturn(7);

        mockMvc.perform(get("/api/v1/assistant/usage")
                        .header(HttpHeaders.AUTHORIZATION, TestJwt.bearer(jwtEncoder, jwtProperties, USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.remainingToday").value(7));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"query\":\"ay\",\"language\":\"es\"}", "{\"language\":\"es\"}", "{}", "",
            "{\"query\":\"algo tranquilo\",\"language\":\"fr\"}"})
    @DisplayName("400 si falta la frase, es muy corta o el idioma no existe")
    void rejectsBadInput(String body) throws Exception {
        mockMvc.perform(ask(body)).andExpect(status().isBadRequest());
        verifyNoInteractions(useCase);
    }

    @Test
    @DisplayName("400 si la frase pasa de 300 caracteres")
    void rejectsLongWish() throws Exception {
        mockMvc.perform(ask("{\"query\":\"" + "a".repeat(301) + "\",\"language\":\"es\"}")).andExpect(status().isBadRequest());
    }

    static Stream<Arguments> errors() {
        return Stream.of(
                Arguments.of(new AssistantUnavailableException("Gemini respondió 500", false), 503, "ASSISTANT_UNAVAILABLE"),
                Arguments.of(new AssistantLimitException(Scope.PERSONAL), 429, "ASSISTANT_PERSONAL_LIMIT"),
                Arguments.of(new AssistantLimitException(Scope.DAILY), 429, "ASSISTANT_DAILY_LIMIT"),
                Arguments.of(new AssistantLimitException(Scope.MONTHLY_BUDGET), 503, "ASSISTANT_PAUSED")
        );
    }

    @ParameterizedTest
    @MethodSource("errors")
    @DisplayName("Cada fallo tiene su código y manda al buscador")
    void translatesErrors(RuntimeException error, int status, String code) throws Exception {
        when(useCase.recommend(any(), any())).thenThrow(error);

        mockMvc.perform(ask(WISH))
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.errorCode").value(code))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.endsWith("Prueba con el buscador.")));
    }
}
