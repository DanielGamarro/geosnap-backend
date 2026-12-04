package com.geosnap.geosnapbackend.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * [REPOSITORIO - TABLA company_memberships] Comprueba si un usuario pertenece activamente a una empresa.
 *
 * Llamado por: AttendanceService antes de permitir un fichaje (si devuelve false -> HTTP 403 Forbidden).
 * Usa JdbcTemplate con SQL directo (SELECT EXISTS) porque solo necesita un booleano sin mapear una @Entity.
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
}
