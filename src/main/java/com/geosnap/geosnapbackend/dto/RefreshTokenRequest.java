package com.geosnap.geosnapbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * [REFRESH / LOGOUT - DTO DE ENTRADA] Molde del JSON que envía el móvil a POST /api/v1/auth/refresh
 * o POST /api/v1/auth/logout para renovar su JWT caducado o cerrar sesión.
 */
public record RefreshTokenRequest(
        @NotBlank @Size(max = 255) String refreshToken
) {
}
