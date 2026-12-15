package com.management.managementapi.service.employee;

import com.management.managementapi.dto.error.ErrorCode;
import com.management.managementapi.exeption.BusinessException;
import com.management.managementapi.model.enums.ProfileRole;

/**
 * O gestor de obra é um perfil <b>sem conta</b>: só nasce por {@code POST /employees/site-managers}.
 * Dar-lhe a role por convite ou criação de conta criava um gestor com login; mudar a role de um
 * gestor (ou a de alguém para gestor) deixava um perfil sem conta como ADMIN/EMPLOYEE, ou um
 * utilizador com conta fora da app. Os quatro caminhos que escrevem a role passam por aqui.
 */
public final class SiteManagerRoleGuard {

    private static final String SITE_MANAGER = ProfileRole.SITE_MANAGER.name();

    private SiteManagerRoleGuard() {
    }

    /** Convite e {@code /auth/admin/create}: criam perfis com conta. */
    public static void requireAccountRole(ProfileRole role) {
        if (role == ProfileRole.SITE_MANAGER) {
            throw new BusinessException(ErrorCode.PROFILE_SITE_MANAGER_ROLE_LOCKED);
        }
    }

    /** {@code PUT /employees/{id}} e {@code PATCH /employees/{id}/role}: manter a mesma role passa sempre. */
    public static void requireRoleChangeAllowed(String currentRole, String newRole) {
        if (SITE_MANAGER.equals(currentRole) != SITE_MANAGER.equals(newRole)) {
            throw new BusinessException(ErrorCode.PROFILE_SITE_MANAGER_ROLE_LOCKED);
        }
    }
}
