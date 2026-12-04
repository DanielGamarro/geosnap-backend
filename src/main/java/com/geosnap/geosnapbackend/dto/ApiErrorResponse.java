package com.geosnap.geosnapbackend.dto;

import java.time.Instant;
import java.util.Map;

/**
 * [MANEJO DE ERRORES - DTO DE SALIDA] Formato único de JSON que devuelve la API cuando ocurre un error.
 *
 * Lo construye GlobalExceptionHandler para que la app Android (y Postman) reciban siempre
 * la misma estructura predecible en lugar de respuestas vacías o trazas internas de Java:
 * - timestamp: momento exacto del error en UTC.
 * - status: código HTTP numérico (400, 401, 403, 404, 409...).
 * - error: nombre estándar del código HTTP (por ejemplo "Unauthorized" o "Bad Request").
 * - message: explicación legible de qué falló.
 * - path: ruta HTTP donde ocurrió el error (por ejemplo "/api/v1/auth/login").
 * - fieldErrors: mapa campo -> mensaje cuando falla @Valid (vacío en otros errores).
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors
) {
}
