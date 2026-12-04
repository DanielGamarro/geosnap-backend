package com.geosnap.geosnapbackend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * [LOGIN - DTO DE ENTRADA] Molde del JSON que envía el móvil a POST /api/v1/auth/login.
 *
 * Se valida automáticamente gracias a @Valid en AuthController antes de entrar al servicio:
 * - email: obligatorio, con formato de correo y máximo 255 caracteres.
 * - password: obligatorio y máximo 72 caracteres (límite de bytes de BCrypt).
 */
public record LoginRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 72) String password
) {
}
