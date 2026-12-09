package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.WorkLocationSummary;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * [UBICACIONES DEL EMPLEADO - PASO 2] Lógica de negocio para listar las oficinas donde puede fichar el usuario.
 *
 * Llamado por: WorkLocationController (GET /api/v1/work-locations).
 * Comprueba primero que el usuario del JWT siga activo (si no -> HTTP 401) y luego consulta
 * en CompanyMembershipRepository todas las oficinas activas de sus empresas activas.
 */
@Service
public class WorkLocationService {

    private final UserRepository userRepository;
    private final CompanyMembershipRepository membershipRepository;

    public WorkLocationService(
            UserRepository userRepository,
            CompanyMembershipRepository membershipRepository) {
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
    }

    @Transactional(readOnly = true)
    public List<WorkLocationSummary> getActiveWorkLocations(UUID userId) {
        // 1. Verificamos que el usuario del JWT exista y no haya sido desactivado (si no -> HTTP 401).
        userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is inactive or unknown."));

        // 2. Devolvemos solo las ubicaciones activas de empresas activas donde tenga membresía activa.
        return membershipRepository.findActiveWorkLocationsForUser(userId);
    }
}
