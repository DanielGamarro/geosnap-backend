package com.geosnap.geosnapbackend.dto;

import java.util.List;

/**
 * [SUPERVISIÓN - DTO DE SALIDA] Respuesta paginada de GET /api/v1/admin/companies/{companyId}/attendance.
 */
public record CompanyAttendanceResponse(
        List<CompanyAttendanceItem> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
