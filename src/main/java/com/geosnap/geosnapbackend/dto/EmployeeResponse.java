package com.geosnap.geosnapbackend.dto;

import com.geosnap.geosnapbackend.entity.CompanyRole;

import java.util.UUID;

/**
 * [ADMIN - DTO DE SALIDA] Molde del JSON que devuelve POST /api/v1/admin/companies/{companyId}/employees (HTTP 201).
 *
 * Seguridad: NO incluye ni password ni passwordHash; las contraseñas nunca salen de la base de datos.
 */
public record EmployeeResponse(
        UUID userId,
        UUID companyId,
        String email,
        String firstName,
        String lastName,
        CompanyRole role,
        boolean active
) {
}
