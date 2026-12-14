package com.geosnap.geosnapbackend.entity;

/**
 * [ENUM] Roles permitidos en la tabla company_memberships (misma lista que el CHECK de V2 en PostgreSQL).
 * - EMPLOYEE: empleado normal (puede ver sus oficinas, fichar y ver su historial).
 * - SUPERVISOR: supervisor de equipo.
 * - COMPANY_ADMIN: administrador de una empresa (puede crear oficinas y empleados de su empresa).
 * - SYSTEM_ADMIN: superadministrador global (único rol que puede asignar SYSTEM_ADMIN).
 */
public enum CompanyRole {
    EMPLOYEE,
    SUPERVISOR,
    COMPANY_ADMIN,
    SYSTEM_ADMIN
}
