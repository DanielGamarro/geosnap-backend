package com.geosnap.geosnapbackend.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de DevDataSeeder: comprueban que crea EMPLOYEE + COMPANY_ADMIN con BCrypt cuando no existen
 * y que es idempotente (no duplica nada si ambos usuarios ya están creados).
 */
class DevDataSeederTests {

    @Test
    @SuppressWarnings("unchecked")
    void skipsSeedingWhenEmployeeAndAdminAlreadyExist() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        UUID companyId = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();

        when(jdbcTemplate.queryForObject(contains("FROM users"), eq(Boolean.class), eq("dev@geosnap.local")))
                .thenReturn(true);
        when(jdbcTemplate.queryForObject(contains("FROM users"), eq(Boolean.class), eq("admin@geosnap.local")))
                .thenReturn(true);
        when(jdbcTemplate.query(contains("FROM users u"), any(RowMapper.class), eq("dev@geosnap.local")))
                .thenReturn(List.of(companyId));
        when(jdbcTemplate.query(contains("FROM work_locations"), any(RowMapper.class), eq(companyId)))
                .thenReturn(List.of(locationId));

        DevDataSeeder seeder = new DevDataSeeder(
                jdbcTemplate, passwordEncoder,
                "dev@geosnap.local", "Dev1234!",
                "admin@geosnap.local", "Admin1234!"
        );
        seeder.run(new DefaultApplicationArguments());

        verify(passwordEncoder, never()).encode(anyString());
        verify(jdbcTemplate, never()).update(anyString(), any(), any(), any());
    }

    @Test
    void seedsCompanyEmployeeAdminAndWorkLocationWhenMissing() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        UUID companyId = UUID.randomUUID();
        UUID employeeId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();

        when(jdbcTemplate.queryForObject(contains("FROM users"), eq(Boolean.class), eq("dev@geosnap.local")))
                .thenReturn(false);
        when(jdbcTemplate.queryForObject(contains("FROM users"), eq(Boolean.class), eq("admin@geosnap.local")))
                .thenReturn(false);
        when(passwordEncoder.encode("Dev1234!")).thenReturn("$2a$10$hashedEmployee");
        when(passwordEncoder.encode("Admin1234!")).thenReturn("$2a$10$hashedAdmin");
        when(jdbcTemplate.queryForObject(contains("INTO companies"), eq(UUID.class), eq("GeoSnap Demo S.L.")))
                .thenReturn(companyId);
        when(jdbcTemplate.queryForObject(
                contains("INTO users"),
                eq(UUID.class),
                eq("dev@geosnap.local"),
                eq("$2a$10$hashedEmployee"),
                eq("Demo"),
                eq("User")))
                .thenReturn(employeeId);
        when(jdbcTemplate.queryForObject(
                contains("INTO users"),
                eq(UUID.class),
                eq("admin@geosnap.local"),
                eq("$2a$10$hashedAdmin"),
                eq("Admin"),
                eq("Demo")))
                .thenReturn(adminId);
        when(jdbcTemplate.queryForObject(
                contains("INTO work_locations"),
                eq(UUID.class),
                eq(companyId),
                eq("Oficina Central Demo"),
                eq(40.4168),
                eq(-3.7038),
                eq(100)))
                .thenReturn(locationId);

        DevDataSeeder seeder = new DevDataSeeder(
                jdbcTemplate, passwordEncoder,
                "dev@geosnap.local", "Dev1234!",
                "admin@geosnap.local", "Admin1234!"
        );
        seeder.run(new DefaultApplicationArguments());

        verify(passwordEncoder).encode("Dev1234!");
        verify(passwordEncoder).encode("Admin1234!");
        verify(jdbcTemplate).update(contains("INTO company_memberships"), eq(companyId), eq(employeeId), eq("EMPLOYEE"));
        verify(jdbcTemplate).update(contains("INTO company_memberships"), eq(companyId), eq(adminId), eq("COMPANY_ADMIN"));
    }
}
