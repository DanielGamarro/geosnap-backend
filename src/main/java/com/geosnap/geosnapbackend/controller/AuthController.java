package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.LoginRequest;
import com.geosnap.geosnapbackend.dto.TokenResponse;
import com.geosnap.geosnapbackend.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * [LOGIN - PASO 1] Controlador REST que recibe las peticiones de inicio de sesión.
 *
 * Flujo: SecurityConfiguration (permitAll) -> AuthController -> AuthService -> UserRepository -> PostgreSQL.
 * No contiene lógica de negocio: solo recibe el JSON convertido en LoginRequest, lo valida (@Valid)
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

    // Endpoint: POST /api/v1/auth/login -> devuelve TokenResponse (HTTP 200), HTTP 401 si falla o HTTP 429 si hay demasiados intentos.
    @PostMapping("/login")
    public TokenResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        return authService.login(request, httpRequest.getRemoteAddr());
    }
}
