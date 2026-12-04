package com.geosnap.geosnapbackend.dto;

import java.util.List;

/**
 * [CONSULTA DE FICHAJES - DTO DE SALIDA] Molde del JSON paginado que devuelve GET /api/v1/attendance.
 *
 * En lugar de devolver el objeto Page interno de Spring (cuyo JSON puede cambiar entre versiones),
 * devolvemos un formato propio, limpio y estable para la app Android:
 * - items: lista de fichajes de la página actual.
 * - page: número de página actual (empieza en 0).
 * - size: máximo de elementos pedidos por página.
 * - totalElements: total de fichajes del empleado en esa empresa.
 * - totalPages: total de páginas disponibles.
 */
public record AttendanceHistoryResponse(
        List<AttendanceHistoryItem> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
