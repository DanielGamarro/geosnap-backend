package com.geosnap.geosnapbackend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * [DESARROLLO - SEEDER AUTOMÁTICO] Crea datos de prueba al arrancar SOLO si está activo el perfil "dev".
 *
 * Gracias a @Profile("dev"), esta clase NO se crea ni se ejecuta nunca en producción ni en el perfil por defecto.
 * Crea de forma idempotente en la misma empresa demo ("GeoSnap Demo S.L."):
 * - un empleado normal (dev@geosnap.local / Dev1234!, rol EMPLOYEE)
 * - un administrador de empresa (admin@geosnap.local / Admin1234!, rol COMPANY_ADMIN)
 * - una ubicación laboral ("Oficina Central Demo", Madrid, radio 100 m)
 */
@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final String seedEmail;
    private final String seedPassword;
    private final String adminEmail;
    private final String adminPassword;

    public DevDataSeeder(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            @Value("${geosnap.dev.seed.email:dev@geosnap.local}") String seedEmail,
            @Value("${geosnap.dev.seed.password:Dev1234!}") String seedPassword,
            @Value("${geosnap.dev.seed.admin-email:admin@geosnap.local}") String adminEmail,
            @Value("${geosnap.dev.seed.admin-password:Admin1234!}") String adminPassword) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.seedEmail = seedEmail;
        this.seedPassword = seedPassword;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        UUID companyId;
        UUID workLocationId;

        Boolean employeeExists = userExists(seedEmail);
        if (Boolean.TRUE.equals(employeeExists)) {
            // Recuperamos la empresa y la oficina ya existentes para el usuario demo.
            List<UUID> companies = jdbcTemplate.query(
                    """
                    SELECT cm.company_id
                    FROM users u
                    JOIN company_memberships cm ON cm.user_id = u.id AND cm.active = true
                    WHERE LOWER(u.email) = LOWER(?)
                    LIMIT 1
                    """,
                    (rs, rowNum) -> rs.getObject("company_id", UUID.class),
                    seedEmail
            );
            companyId = companies.isEmpty() ? createDemoCompany() : companies.getFirst();
            workLocationId = findFirstActiveLocationId(companyId);
            if (workLocationId == null) {
                workLocationId = createDemoLocation(companyId);
            }
        } else {
            // Primera vez: creamos empresa, usuario EMPLOYEE y oficina demo.
            companyId = createDemoCompany();
            createUserWithMembership(companyId, seedEmail, seedPassword, "Demo", "User", "EMPLOYEE");
            workLocationId = createDemoLocation(companyId);
        }

        // Aseguramos también el usuario COMPANY_ADMIN en esa misma empresa (para probar endpoints /api/v1/admin/**).
        if (!Boolean.TRUE.equals(userExists(adminEmail))) {
            createUserWithMembership(companyId, adminEmail, adminPassword, "Admin", "Demo", "COMPANY_ADMIN");
        }

        log.info("DevDataSeeder listo -> employee={}, admin={}, companyId={}, workLocationId={}",
                seedEmail, adminEmail, companyId, workLocationId);
    }

    private Boolean userExists(String email) {
        return jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM users WHERE LOWER(email) = LOWER(?))",
                Boolean.class,
                email
        );
    }

    private UUID createDemoCompany() {
        return jdbcTemplate.queryForObject(
                "INSERT INTO companies (name) VALUES (?) RETURNING id",
                UUID.class,
                "GeoSnap Demo S.L."
        );
    }

    private void createUserWithMembership(
            UUID companyId,
            String email,
            String rawPassword,
            String firstName,
            String lastName,
            String role) {
        String passwordHash = passwordEncoder.encode(rawPassword);
        UUID userId = jdbcTemplate.queryForObject("""
                INSERT INTO users (email, password_hash, first_name, last_name)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """,
                UUID.class,
                email,
                passwordHash,
                firstName,
                lastName
        );
        jdbcTemplate.update("""
                INSERT INTO company_memberships (company_id, user_id, role)
                VALUES (?, ?, ?)
                """,
                companyId,
                userId,
                role
        );
    }

    private UUID findFirstActiveLocationId(UUID companyId) {
        List<UUID> locations = jdbcTemplate.query(
                "SELECT id FROM work_locations WHERE company_id = ? AND active = true LIMIT 1",
                (rs, rowNum) -> rs.getObject("id", UUID.class),
                companyId
        );
        return locations.isEmpty() ? null : locations.getFirst();
    }

    private UUID createDemoLocation(UUID companyId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO work_locations (company_id, name, latitude, longitude, radius_meters)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """,
                UUID.class,
                companyId,
                "Oficina Central Demo",
                40.4168,
                -3.7038,
                100
        );
    }
}
