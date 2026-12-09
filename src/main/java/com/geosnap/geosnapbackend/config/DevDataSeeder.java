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

import java.util.UUID;

/**
 * [DESARROLLO - SEEDER AUTOMÁTICO] Crea datos de prueba al arrancar SOLO si está activo el perfil "dev".
 *
 * Gracias a @Profile("dev"), esta clase NO se crea ni se ejecuta nunca en producción ni en el perfil por defecto.
 * Al implementar ApplicationRunner, Spring ejecuta automáticamente el método run(...) justo al terminar de arrancar
 * (después de que Flyway haya creado las tablas V1 y V2).
 *
 * Es idempotente: si el usuario de prueba ya existe en PostgreSQL, no vuelve a insertar nada ni crea duplicados.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final String seedEmail;
    private final String seedPassword;

    public DevDataSeeder(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            @Value("${geosnap.dev.seed.email:dev@geosnap.local}") String seedEmail,
            @Value("${geosnap.dev.seed.password:Dev1234!}") String seedPassword) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.seedEmail = seedEmail;
        this.seedPassword = seedPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // 1. Comprobamos si el usuario demo ya existe para no duplicar datos al reiniciar la app.
        Boolean alreadyExists = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM users WHERE LOWER(email) = LOWER(?))",
                Boolean.class,
                seedEmail
        );
        if (Boolean.TRUE.equals(alreadyExists)) {
            // Si ya existe, leemos sus IDs para mostrarlos siempre en consola al arrancar en modo dev.
            jdbcTemplate.query("""
                    SELECT cm.company_id, wl.id AS work_location_id
                    FROM users u
                    JOIN company_memberships cm ON cm.user_id = u.id AND cm.active = true
                    LEFT JOIN work_locations wl ON wl.company_id = cm.company_id AND wl.active = true
                    WHERE LOWER(u.email) = LOWER(?)
                    LIMIT 1
                    """,
                    rs -> {
                        log.info("DevDataSeeder (ya existente) -> email={}, companyId={}, workLocationId={}",
                                seedEmail, rs.getObject("company_id", UUID.class), rs.getObject("work_location_id", UUID.class));
                    },
                    seedEmail
            );
            return;
        }

        // 2. Insertamos empresa, usuario (con contraseña hasheada con BCrypt), membresía y ubicación laboral.
        UUID companyId = jdbcTemplate.queryForObject(
                "INSERT INTO companies (name) VALUES (?) RETURNING id",
                UUID.class,
                "GeoSnap Demo S.L."
        );

        String passwordHash = passwordEncoder.encode(seedPassword);
        UUID userId = jdbcTemplate.queryForObject("""
                INSERT INTO users (email, password_hash, first_name, last_name)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """,
                UUID.class,
                seedEmail,
                passwordHash,
                "Demo",
                "User"
        );

        jdbcTemplate.update("""
                INSERT INTO company_memberships (company_id, user_id, role)
                VALUES (?, ?, 'EMPLOYEE')
                """,
                companyId,
                userId
        );

        UUID workLocationId = jdbcTemplate.queryForObject("""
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

        // 3. Mostramos los IDs en el log de arranque para poder copiarlos directamente a Postman o Android.
        log.info("DevDataSeeder listo -> email={}, companyId={}, workLocationId={}",
                seedEmail, companyId, workLocationId);
    }
}
