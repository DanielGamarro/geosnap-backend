package com.geosnap.geosnapbackend.repository;

import com.geosnap.geosnapbackend.dto.WorkLocationSummary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * [REPOSITORIO - TABLA company_memberships] Consultas de pertenencia a empresa y ubicaciones asignadas.
 *
 * Llamado por:
 * - AttendanceService (hasActiveMembership) antes de permitir un fichaje o consultar historial.
 * - WorkLocationService (findActiveWorkLocationsForUser) para listar las oficinas activas del empleado.
 *
 * Usa JdbcTemplate con SQL directo porque consulta relaciones entre varias tablas sin necesidad de mapear entidades extra.
 */
@Repository
public class CompanyMembershipRepository {

    private final JdbcTemplate jdbcTemplate;

    public CompanyMembershipRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean hasActiveMembership(UUID companyId, UUID userId) {
        Boolean active = jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1
                    FROM company_memberships
                    WHERE company_id = ?
                      AND user_id = ?
                      AND active = true
                )
                """, Boolean.class, companyId, userId);
        return Boolean.TRUE.equals(active);
    }

    // Comprueba autorización por rol: devuelve el rol activo del usuario en esa empresa solo si es administrador.
    public java.util.Optional<String> findActiveAdminRole(UUID companyId, UUID userId) {
        List<String> roles = jdbcTemplate.query("""
                SELECT role
                FROM company_memberships
                WHERE company_id = ?
                  AND user_id = ?
                  AND active = true
                  AND role IN ('COMPANY_ADMIN', 'SYSTEM_ADMIN')
                """,
                (rs, rowNum) -> rs.getString("role"),
                companyId,
                userId
        );
        return roles.stream().findFirst();
    }

    // Comprueba si el usuario tiene rol activo de SUPERVISOR, COMPANY_ADMIN o SYSTEM_ADMIN en esa empresa concreta.
    public boolean hasActiveSupervisorOrAdminRole(UUID companyId, UUID userId) {
        Boolean allowed = jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1
                    FROM company_memberships
                    WHERE company_id = ?
                      AND user_id = ?
                      AND active = true
                      AND role IN ('SUPERVISOR', 'COMPANY_ADMIN', 'SYSTEM_ADMIN')
                )
                """, Boolean.class, companyId, userId);
        return Boolean.TRUE.equals(allowed);
    }

    // Crea una membresía activa asociando un usuario recién dado de alta con su empresa y rol.
    public void createMembership(UUID companyId, UUID userId, String role) {
        jdbcTemplate.update("""
                INSERT INTO company_memberships (company_id, user_id, role)
                VALUES (?, ?, ?)
                """,
                companyId,
                userId,
                role
        );
    }

    // Devuelve todas las ubicaciones laborales activas de las empresas activas donde el usuario tiene membresía activa.
    public List<WorkLocationSummary> findActiveWorkLocationsForUser(UUID userId) {
        return jdbcTemplate.query("""
                SELECT wl.id AS work_location_id,
                       c.id AS company_id,
                       c.name AS company_name,
                       wl.name AS location_name,
                       wl.latitude,
                       wl.longitude,
                       wl.radius_meters,
                       cm.role
                FROM company_memberships cm
                JOIN companies c ON c.id = cm.company_id
                JOIN work_locations wl ON wl.company_id = c.id
                WHERE cm.user_id = ?
                  AND cm.active = true
                  AND c.active = true
                  AND wl.active = true
                ORDER BY c.name ASC, wl.name ASC
                """,
                (rs, rowNum) -> new WorkLocationSummary(
                        rs.getObject("work_location_id", UUID.class),
                        rs.getObject("company_id", UUID.class),
                        rs.getString("company_name"),
                        rs.getString("location_name"),
                        rs.getDouble("latitude"),
                        rs.getDouble("longitude"),
                        rs.getInt("radius_meters"),
                        rs.getString("role")
                ),
                userId
        );
    }
}
