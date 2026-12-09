package com.geosnap.geosnapbackend.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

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
 * Tests unitarios de DevDataSeeder: comprueban que crea los datos demo con BCrypt cuando no existen
 * y que es idempotente (no duplica nada si el usuario demo ya está creado).
 */
class DevDataSeederTests {

    @Test
    void skipsSeedingWhenDemoUserAlreadyExists() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(jdbcTemplate.queryForObject(contains("FROM users"), eq(Boolean.class), eq("dev@geosnap.local")))
                .thenReturn(true);

        DevDataSeeder seeder = new DevDataSeeder(jdbcTemplate, passwordEncoder, "dev@geosnap.local", "Dev1234!");
        seeder.run(new DefaultApplicationArguments());

        verify(passwordEncoder, never()).encode(anyString());
        verify(jdbcTemplate, never()).update(anyString(), any(), any());
    }

    @Test
    void seedsCompanyUserMembershipAndWorkLocationWhenMissing() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();

        when(jdbcTemplate.queryForObject(contains("FROM users"), eq(Boolean.class), eq("dev@geosnap.local")))
                .thenReturn(false);
        when(passwordEncoder.encode("Dev1234!")).thenReturn("$2a$10$hashedPassword");
        when(jdbcTemplate.queryForObject(contains("INTO companies"), eq(UUID.class), eq("GeoSnap Demo S.L.")))
                .thenReturn(companyId);
        when(jdbcTemplate.queryForObject(
                contains("INTO users"),
                eq(UUID.class),
                eq("dev@geosnap.local"),
                eq("$2a$10$hashedPassword"),
                eq("Demo"),
                eq("User")))
                .thenReturn(userId);
        when(jdbcTemplate.queryForObject(
                contains("INTO work_locations"),
                eq(UUID.class),
                eq(companyId),
                eq("Oficina Central Demo"),
                eq(40.4168),
                eq(-3.7038),
                eq(100)))
                .thenReturn(locationId);

        DevDataSeeder seeder = new DevDataSeeder(jdbcTemplate, passwordEncoder, "dev@geosnap.local", "Dev1234!");
        seeder.run(new DefaultApplicationArguments());

        verify(passwordEncoder).encode("Dev1234!");
        verify(jdbcTemplate).update(contains("INTO company_memberships"), eq(companyId), eq(userId));
    }
}
