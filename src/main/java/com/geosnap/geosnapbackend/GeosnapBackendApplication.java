package com.geosnap.geosnapbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * [ARRANQUE - PASO 1] Punto de entrada de toda la aplicación Spring Boot.
 *
 * Al ejecutarse, @SpringBootApplication escanea este paquete y sus subpaquetes para:
 * 1. Leer application.properties y aplicar migraciones Flyway en PostgreSQL.
 * 2. Cargar configuraciones (JwtConfiguration, SecurityConfiguration).
 * 3. Crear y conectar automáticamente todos los Beans (Repositories, Services y Controllers).
 * 4. Levantar el servidor web para escuchar peticiones HTTP.
 */
@SpringBootApplication
public class GeosnapBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(GeosnapBackendApplication.class, args);
    }




}
