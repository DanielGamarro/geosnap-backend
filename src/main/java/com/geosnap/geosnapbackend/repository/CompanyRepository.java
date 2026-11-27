package com.geosnap.geosnapbackend.repository;

import com.geosnap.geosnapbackend.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, UUID> {

    Optional<Company> findByIdAndActiveTrue(UUID id);
}
