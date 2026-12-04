package com.geosnap.geosnapbackend.dto;

/**
 * [LOGIN - DTO DE SALIDA] Molde del JSON que devuelve POST /api/v1/auth/login cuando el login es correcto.
 *
 * El móvil guarda accessToken y lo enviará después en la cabecera "Authorization: Bearer <accessToken>"
 * para poder fichar en POST /api/v1/attendance.
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds
) {
}
