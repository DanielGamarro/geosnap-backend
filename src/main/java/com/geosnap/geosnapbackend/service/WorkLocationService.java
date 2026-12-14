package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.CreateWorkLocationRequest;
import com.geosnap.geosnapbackend.dto.WorkLocationSummary;
import com.geosnap.geosnapbackend.entity.Company;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.entity.WorkLocation;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.CompanyRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import com.geosnap.geosnapbackend.repository.WorkLocationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * [UBICACIONES LABORALES - SERVICIO] Lógica de negocio para listar y crear oficinas.
 *
 * Llamado por:
 * - WorkLocationController (GET /api/v1/work-locations) -> cualquier empleado activo ve sus oficinas.
 * - AdminWorkLocationController (POST /api/v1/admin/companies/{companyId}/work-locations) -> solo COMPANY_ADMIN / SYSTEM_ADMIN.
 */
@Service
public class WorkLocationService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final WorkLocationRepository workLocationRepository;

    public WorkLocationService(
            UserRepository userRepository,
            CompanyRepository companyRepository,
            CompanyMembershipRepository membershipRepository,
            WorkLocationRepository workLocationRepository) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.membershipRepository = membershipRepository;
        this.workLocationRepository = workLocationRepository;
    }

    @Transactional(readOnly = true)
    public List<WorkLocationSummary> getActiveWorkLocations(UUID userId) {
        // 1. Verificamos que el usuario del JWT exista y no haya sido desactivado (si no -> HTTP 401).
        requireActiveUser(userId);

        // 2. Devolvemos solo las ubicaciones activas de empresas activas donde tenga membresía activa.
        return membershipRepository.findActiveWorkLocationsForUser(userId);
    }

    /**
     * [ADMIN - CREAR OFICINA] Crea una nueva sede laboral para una empresa.
     * Exige que el usuario autenticado tenga rol activo COMPANY_ADMIN o SYSTEM_ADMIN en esa empresa (si no -> HTTP 403).
     */
    @Transactional
    public WorkLocationSummary createWorkLocation(UUID userId, UUID companyId, CreateWorkLocationRequest request) {
        // 1. Comprobamos que el usuario del JWT exista y siga activo (si no -> HTTP 401).
        requireActiveUser(userId);

        // 2. Comprobamos que la empresa esté activa y que el usuario tenga rol administrador en ella (si no -> HTTP 403).
        Company company = companyRepository.findByIdAndActiveTrue(companyId).orElse(null);
        String adminRole = membershipRepository.findActiveAdminRole(companyId, userId).orElse(null);
        if (company == null || adminRole == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Admin role for this company is required."
            );
        }

        // 3. Creamos y guardamos la nueva WorkLocation en PostgreSQL.
        WorkLocation saved = workLocationRepository.saveAndFlush(WorkLocation.create(
                companyId,
                request.name(),
                request.latitude(),
                request.longitude(),
                request.radiusMeters()
        ));

        return new WorkLocationSummary(
                saved.getId(),
                saved.getCompanyId(),
                company.getName(),
                saved.getName(),
                saved.getLatitude(),
                saved.getLongitude(),
                saved.getRadiusMeters(),
                adminRole
        );
    }

    private void requireActiveUser(UUID userId) {
        userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is inactive or unknown."));
    }
}
