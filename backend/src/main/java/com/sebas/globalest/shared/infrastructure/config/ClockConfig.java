package com.sebas.globalest.shared.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Qué es: el reloj oficial de la aplicación, en hora UTC.
 *
 * <p>Para qué sirve: las clases piden la hora a este reloj y, en las pruebas, se puede poner uno
 * parado en una fecha fija.
 */
@Configuration
public class ClockConfig {

    // clock, se nutre de Clock.systemUTC() para enviar (Clock) a -> RegisterUserService, LoginService, RefreshTokenService, CreateTourService y GetTourDetailService
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
