package com.sebas.globalest.assistant.infrastructure.adapter.in.web;

import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AssistantController.class)
@Import({SecurityConfig.class, JwtCodecConfig.class, ProblemDetailExceptionHandler.class})
class AssistantDisabledTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private JwtProperties jwtProperties;

    @Test
    @DisplayName("Apagado, que es como viene, la ruta no existe")
    void answersNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/assistant/recommendations")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"algo tranquilo\",\"language\":\"es\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestJwt.bearer(jwtEncoder, jwtProperties, UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }
}
