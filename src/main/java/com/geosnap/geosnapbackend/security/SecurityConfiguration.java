package com.geosnap.geosnapbackend.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.Customizer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * [ARRANQUE - PASO 3 / PORTERO DE TODAS LAS PETICIONES HTTP]
 *
 * Toda petición que llega del móvil pasa primero por aquí antes de tocar ningún Controller:
 * - POST /api/v1/auth/login, /refresh, /logout y /api/v1/health son públicos (permitAll).
 * - Swagger UI (/swagger-ui/** y /v3/api-docs/**) solo se abre cuando springdoc.swagger-ui.enabled=true (perfil dev).
 * - Cualquier otra ruta (como POST /api/v1/attendance) exige un JWT válido en la cabecera Authorization: Bearer <token>.
 * - No se guardan sesiones en memoria (STATELESS): cada petición protegida debe traer su propio JWT.
 */
@Configuration
public class SecurityConfiguration {

    // Bean usado por AuthService para comparar contraseñas contra el hash BCrypt guardado en PostgreSQL.
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Define la cadena de filtros de seguridad que inspecciona cada petición HTTP entrante.
    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${springdoc.swagger-ui.enabled:false}") boolean swaggerEnabled) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll();
                    authorize.requestMatchers("/api/v1/health").permitAll();
                    if (swaggerEnabled) {
                        authorize.requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll();
                    }
                    authorize.anyRequest().authenticated();
                })
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()))
                .build();
    }
}
