package com.management.managementapi.service.employee;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.management.managementapi.dto.employee.*;

import java.util.List;
import java.util.UUID;

public interface EmployeeService {
    EmployeeResponseDTO getById(UUID id);

    // Apenas declaração - sem implementação
    Page<EmployeeResponseDTO> search(String q, String role, String status, Pageable pageable, String sortBy, String sortDir);

    /**
     * Lista leve (id, nome, email, role) para pickers — ex. atribuir uma tarefa a um utilizador.
     * Não pagina nem expõe telefone/foto/estado/timestamps.
     */
    List<EmployeeAssignableDTO> listAssignable();

    /** Gestor de obra: perfil {@code SITE_MANAGER} sem conta (auth_user_id nulo). */
    EmployeeResponseDTO createSiteManager(SiteManagerCreateRequestDTO dto);

    EmployeeResponseDTO update(UUID id, EmployeeUpdateRequestDTO dto);

    EmployeeResponseDTO updateRole(UUID id, EmployeeRolePatchRequestDTO dto);

    List<EmployeeResponseDTO> getDeletedProfiles();

    EmployeeResponseDTO restoreProfile(UUID id);

    EmployeeResponseDTO blockProfile(UUID id);

    EmployeeResponseDTO unblockProfile(UUID id);

    void deleteProfile(UUID id);
}
