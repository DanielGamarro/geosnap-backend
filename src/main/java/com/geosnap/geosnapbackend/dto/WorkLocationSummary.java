package com.geosnap.geosnapbackend.dto;

import java.util.UUID;

/**
 * [UBICACIONES DEL EMPLEADO - DTO DE SALIDA] Molde de cada oficina disponible para el usuario autenticado.
 *
 * Lo devuelve GET /api/v1/work-locations para que la app Android (tras hacer login) sepa automáticamente
 * qué companyId y workLocationId usar al fichar, y pueda dibujar el radio de geofence en el mapa.
 */
public record WorkLocationSummary(
        UUID workLocationId,
        UUID companyId,
        String companyName,
        String name,
        double latitude,
        double longitude,
        int radiusMeters,
        String role
) {
}
