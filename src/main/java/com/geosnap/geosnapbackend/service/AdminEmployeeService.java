package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.CreateEmployeeRequest;
import com.geosnap.geosnapbackend.dto.EmployeeResponse;
import com.geosnap.geosnapbackend.entity.CompanyRole;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.repository.CompanyMembershipRepository;
import com.geosnap.geosnapbackend.repository.CompanyRepository;
import com.geosnap.geosnapbackend.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/**
 * [ADMIN - ALTA DE EMPLEADOS] Lógica de negocio para dar de alta usuarios y vincularlos a una empresa.
 *
 * Llamado por: AdminEmployeeController (POST /api/v1/admin/companies/{companyId}/employees).
 * Reglas de seguridad:
 * 1. El usuario que llama debe estar activo (si no -> 401) y tener rol COMPANY_ADMIN o SYSTEM_ADMIN en la empresa (si no -> 403).
 * 2. Prevención de escalada de privilegios: solo un SYSTEM_ADMIN puede asignar el rol SYSTEM_ADMIN (si no -> 403).
 * 3. Email único (ignorando mayúsculas): si ya existe -> 409 Conflict.
 * 4. Contraseña hasheada con BCrypt y nunca devuelta en EmployeeResponse.
 */
@Service
public class AdminEmployeeService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminEmployeeService(
            UserRepository userRepository,
            CompanyRepository companyRepository,
            CompanyMembershipRepository membershipRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.membershipRepository = membershipRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // @Transactional ("todo o nada"): si falla crear la membresía, PostgreSQL deshace también la creación del usuario.
    @Transactional
    public EmployeeResponse createEmployee(UUID actorUserId, UUID companyId, CreateEmployeeRequest request) {
        // 1. Comprobamos que el administrador autenticado exista y siga activo (401).
        userRepository.findById(actorUserId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is inactive or unknown."));

        // 2. Comprobamos empresa activa y rol administrador en esa empresa (403).
        String actorRole = membershipRepository.findActiveAdminRole(companyId, actorUserId).orElse(null);
        if (companyRepository.findByIdAndActiveTrue(companyId).isEmpty() || actorRole == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin role for this company is required.");
        }

        // 3. Evitamos escalada de privilegios: un COMPANY_ADMIN no puede crear un SYSTEM_ADMIN.
        if (request.role() == CompanyRole.SYSTEM_ADMIN && !"SYSTEM_ADMIN".equals(actorRole)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only SYSTEM_ADMIN can assign SYSTEM_ADMIN role.");
        }

        // 4. Comprobamos el límite de 72 bytes UTF-8 que exige BCrypt.
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds 72 UTF-8 bytes.");
        }

        // 5. Normalizamos email y comprobamos que no exista ya (409 Conflict).
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this email already exists.");
        }

        // 6. Hasheamos la contraseña con BCrypt, guardamos el usuario y creamos su membresía en la misma transacción.
        User newUser = User.create(
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.firstName().trim(),
                request.lastName().trim()
        );
        User saved;
        try {
            saved = userRepository.saveAndFlush(newUser);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this email already exists.", exception);
        }

        membershipRepository.createMembership(companyId, saved.getId(), request.role().name());

        return new EmployeeResponse(
                saved.getId(),
                companyId,
                saved.getEmail(),
                saved.getFirstName(),
                saved.getLastName(),
                request.role(),
                saved.isActive()
        );
    }
}
