package com.geosnap.geosnapbackend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * [DOCUMENTACIÓN - SOLO PERFIL DEV] Configura los metadatos de Swagger/OpenAPI y el botón "Authorize" (Bearer JWT).
 *
 * Al llevar @Profile("dev") y estar desactivado springdoc en application.properties por defecto,
 * Swagger solo está disponible en desarrollo local (http://localhost:8080/swagger-ui/index.html)
 * y nunca queda expuesto en producción.
 */
@Configuration
@Profile("dev")
public class OpenApiConfiguration {

    private static final String BEARER_SCHEME_NAME = "bearerAuth";

    @Bean
    OpenAPI geoSnapOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("GeoSnap Attendance API")
                        .version("v1")
                        .description("API REST del TFG GeoSnap Attendance: autenticación JWT + refresh tokens, geofencing Haversine, idempotencia offline, antifraude y panel de administración."))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME_NAME))
                .components(new Components().addSecuritySchemes(
                        BEARER_SCHEME_NAME,
                        new SecurityScheme()
                                .name(BEARER_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                ));
    }
}
