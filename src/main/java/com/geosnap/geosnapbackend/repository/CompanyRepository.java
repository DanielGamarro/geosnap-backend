package com.geosnap.geosnapbackend.repository;

import com.geosnap.geosnapbackend.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;

/**
 * [REPOSITORIO - TABLA companies] Acceso a datos de empresas mediante Spring Data JPA.
 *
 * Llamado por: AttendanceService para verificar que la empresa existe y está activa (active = true).
 */
public interface CompanyRepository extends JpaRepository<Company, UUID> {

    Optional<Company> findByIdAndActiveTrue(UUID id);
}
