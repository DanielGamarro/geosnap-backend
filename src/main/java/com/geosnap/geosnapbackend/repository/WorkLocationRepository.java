package com.geosnap.geosnapbackend.repository;

import com.geosnap.geosnapbackend.entity.WorkLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WorkLocationRepository extends JpaRepository<WorkLocation, UUID> {

    Optional<WorkLocation> findByIdAndCompanyIdAndActiveTrue(UUID id, UUID companyId);
}
