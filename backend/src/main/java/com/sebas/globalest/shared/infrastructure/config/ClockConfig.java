package com.sebas.globalest.shared.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ClockConfig {

    // clock, se nutre de Clock.systemUTC() para enviar (Clock) a -> RegisterUserService, LoginService, RefreshTokenService, CreateTourService y GetTourDetailService
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
