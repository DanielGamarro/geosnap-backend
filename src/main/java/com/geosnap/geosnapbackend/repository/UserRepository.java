package com.geosnap.geosnapbackend.repository;

import com.geosnap.geosnapbackend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * [REPOSITORIO - TABLA users] Acceso a datos de usuarios mediante Spring Data JPA.
 *
 * Llamado por: AuthService (findByEmailIgnoreCase) y AttendanceService (findById).
 * Spring genera automáticamente el SQL a partir del nombre del método.
 */
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCase(String email);
}
