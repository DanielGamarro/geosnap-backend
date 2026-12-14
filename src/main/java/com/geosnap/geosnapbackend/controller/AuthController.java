package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.LoginRequest;
import com.geosnap.geosnapbackend.dto.RefreshTokenRequest;
import com.geosnap.geosnapbackend.dto.TokenResponse;
import com.geosnap.geosnapbackend.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * [AUTENTICACIÓN - PASO 1] Controlador REST para login, renovación de JWT y cierre de sesión.
 *
 * Flujo: SecurityConfiguration (permitAll) -> AuthController -> AuthService -> UserRepository / RefreshTokenRepository.
 * No contiene lógica de negocio: solo recibe el JSON convertido en DTO, lo valida (@Valid)
 * y delega el trabajo en AuthService.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    // Inyección de dependencias: Spring entrega automáticamente el Bean de AuthService.
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // Endpoint: POST /api/v1/auth/login -> devuelve accessToken + refreshToken (HTTP 200), 401 si falla o 429 si hay demasiados intentos.
    @PostMapping("/login")
    public TokenResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        return authService.login(request, httpRequest.getRemoteAddr());
    }

    // Endpoint: POST /api/v1/auth/refresh -> intercambia un refreshToken válido por un JWT nuevo + refreshToken rotado (HTTP 200).
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request);
    }

    // Endpoint: POST /api/v1/auth/logout -> revoca el refreshToken en PostgreSQL y responde HTTP 204 No Content.
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }
}
