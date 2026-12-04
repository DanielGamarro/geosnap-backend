package com.geosnap.geosnapbackend.repository;

import com.geosnap.geosnapbackend.entity.WorkLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * [REPOSITORIO - TABLA work_locations] Acceso a ubicaciones laborales mediante Spring Data JPA.
 *
 * Llamado por: AttendanceService para buscar una ubicación activa que pertenezca a la empresa indicada.
 */
public interface WorkLocationRepository extends JpaRepository<WorkLocation, UUID> {

    Optional<WorkLocation> findByIdAndCompanyIdAndActiveTrue(UUID id, UUID companyId);
}
