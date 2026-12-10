package com.management.managementapi.controller;

import com.management.managementapi.dto.employee.*;
import com.management.managementapi.service.employee.EmployeeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(value = "/employees", produces = MediaType.APPLICATION_JSON_VALUE)
@Validated
public class EmployeesController {

    private final EmployeeService service;

    public EmployeesController(EmployeeService service) {
        this.service = service;
    }

    @Operation(summary = "Detalhe de funcionário por ID")
    @ApiResponse(responseCode = "200", description = "OK")
    @PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT')")
    @GetMapping("/{id}")
    public EmployeeResponseDTO getById(
            @Parameter(description = "ID do funcionário (profile.id)")
            @PathVariable UUID id
    ) {
        return service.getById(id);
    }

    @Operation(summary = "Lista leve de utilizadores para pickers (ex.: atribuir tarefa)",
            description = "Devolve só id, nome, email e role — sem telefone, foto, estado ou timestamps.")
    @ApiResponse(responseCode = "200", description = "OK")
    @PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT')")
    @GetMapping("/assignable")
    public List<EmployeeAssignableDTO> listAssignable() {
        return service.listAssignable();
    }

    @Operation(summary = "Listar funcionários com filtros e paginação",
            description = """
                Pesquisa por `q` em nome, email ou telefone.
                Filtros: `role`, `status`.
                Ordenação: `sortBy` = createdAt (omissão) | name | email | phoneNumber | role | status;
                outro valor cai em createdAt. `sortDir` = asc|desc.
                """)
    @ApiResponse(responseCode = "200", description = "OK")
    @PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT')")
    @GetMapping
    public Page<EmployeeResponseDTO> search(
            @Parameter(description = "Pesquisa livre (nome, email, telefone)") @RequestParam(required = false) String q,
            @Parameter(description = "Role (texto do enum)") @RequestParam(required = false) String role,
            @Parameter(description = "Status (texto do enum)") @RequestParam(required = false) String status,
            @Parameter(description = "Página (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamanho da página") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Coluna de ordenação (createdAt, name, email, phoneNumber, role, status)") @RequestParam(defaultValue = "createdAt") String sortBy,
            @Parameter(description = "Direção de ordenação (asc|desc)") @RequestParam(defaultValue = "desc") String sortDir
    ) {
        Pageable pageable = PageRequest.of(page, size); // ordenação controlada no SQL, por lista fixa de colunas
        return service.search(q, role, status, pageable, sortBy, sortDir);
    }

    @Operation(summary = "Criar gestor de obra (perfil sem conta)",
            description = "Perfil com role SITE_MANAGER e sem auth_user_id: não entra na app, é o dono das folhas de caixa.")
    @ApiResponse(responseCode = "201", description = "Criado")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/site-managers")
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeResponseDTO createSiteManager(@Valid @RequestBody SiteManagerCreateRequestDTO body) {
        return service.createSiteManager(body);
    }

    @Operation(summary = "Editar funcionário (PUT)")
    @ApiResponse(responseCode = "200", description = "Atualizado")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public EmployeeResponseDTO update(
            @PathVariable UUID id,
            @Valid @RequestBody EmployeeUpdateRequestDTO body
    ) {
        return service.update(id, body);
    }

    @Operation(summary = "Eliminar conta de funcionário — soft delete (DELETE)")
    @ApiResponse(responseCode = "204", description = "Eliminado")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProfile(@PathVariable UUID id) {
        service.deleteProfile(id);
    }

    @Operation(summary = "Bloquear conta de funcionário (PATCH)")
    @ApiResponse(responseCode = "200", description = "Conta bloqueada")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/block")
    public EmployeeResponseDTO blockProfile(@PathVariable UUID id) {
        return service.blockProfile(id);
    }

    @Operation(summary = "Desbloquear conta de funcionário (PATCH)")
    @ApiResponse(responseCode = "200", description = "Conta desbloqueada")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/unblock")
    public EmployeeResponseDTO unblockProfile(@PathVariable UUID id) {
        return service.unblockProfile(id);
    }

    @Operation(summary = "Mudar role do funcionário (PATCH)")
    @ApiResponse(responseCode = "200", description = "Atualizado")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/role")
    public EmployeeResponseDTO patchRole(
            @PathVariable UUID id,
            @Valid @RequestBody EmployeeRolePatchRequestDTO body
    ) {
        return service.updateRole(id, body);
    }
}
