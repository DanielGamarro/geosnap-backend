package com.geosnap.geosnapbackend.dto;

/**
 * [LOGIN / REFRESH - DTO DE SALIDA] Molde del JSON que devuelven POST /api/v1/auth/login y POST /api/v1/auth/refresh.
 *
 * - accessToken: JWT de corta duración (15 min) para enviar en "Authorization: Bearer <accessToken>" al fichar.
 * - refreshToken: token de larga duración (7 días) para pedir un JWT nuevo cuando caduque el anterior.
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        String refreshToken,
        long refreshExpiresInSeconds
) {
}
