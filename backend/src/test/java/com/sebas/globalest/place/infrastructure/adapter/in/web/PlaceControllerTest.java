package com.sebas.globalest.place.infrastructure.adapter.in.web;

import com.sebas.globalest.place.domain.exception.PlaceNotFoundException;
import com.sebas.globalest.place.domain.exception.PlaceSearchUnavailableException;
import com.sebas.globalest.place.domain.model.Place;
import com.sebas.globalest.place.domain.port.in.FindPlaceUseCase;
import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PlaceController.class)
@Import({SecurityConfig.class, JwtCodecConfig.class, ProblemDetailExceptionHandler.class})
class PlaceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FindPlaceUseCase findPlaceUseCase;

    @Test
    @DisplayName("GET /api/v1/places es público y devuelve el punto y el radio")
    void shouldReturnPlaceWithoutSession() throws Exception {
        when(findPlaceUseCase.find("madrid")).thenReturn(new Place("Madrid", 40.4, -3.7, 20_000));

        mockMvc.perform(get("/api/v1/places").param("q", "madrid"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Madrid"))
                .andExpect(jsonPath("$.lat").value(40.4))
                .andExpect(jsonPath("$.lon").value(-3.7))
                .andExpect(jsonPath("$.radiusMeters").value(20_000.0));
    }

    @Test
    @DisplayName("404 si no existe y 503 si el servicio de mapas no responde")
    void shouldTranslateErrors() throws Exception {
        when(findPlaceUseCase.find("xyz")).thenThrow(new PlaceNotFoundException());
        when(findPlaceUseCase.find("madrid")).thenThrow(new PlaceSearchUnavailableException(null));

        mockMvc.perform(get("/api/v1/places").param("q", "xyz"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PLACE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/places").param("q", "madrid"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("PLACE_SEARCH_UNAVAILABLE"));
    }

    @Test
    @DisplayName("Propaga Accept-Language al caso de uso")
    void shouldForwardAcceptLanguageHeader() throws Exception {
        when(findPlaceUseCase.find("barcelona", "ca-ES")).thenReturn(new Place("Barcelona", 41.38, 2.17, 15_000));

        mockMvc.perform(get("/api/v1/places").param("q", "barcelona").header("Accept-Language", "ca-ES"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Barcelona"));
    }
}
