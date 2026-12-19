package com.sebas.globalest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Qué es: el punto de arranque del backend.
 *
 * <p>Para qué sirve: es lo primero que se ejecuta al lanzar la aplicación.
 *
 * <p>Por dentro: Spring Boot recorre los paquetes de com.sebas.globalest, encuentra las clases
 * marcadas con @Service, @Repository, @RestController, etc., las crea y las conecta entre sí.
 */
@SpringBootApplication
public class GlobalestApplication {

	public static void main(String[] args) {
		SpringApplication.run(GlobalestApplication.class, args);
	}

}
