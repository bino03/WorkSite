package com.management.managementapi.service.employee;

import com.management.managementapi.dto.employee.EmployeeRolePatchRequestDTO;
import com.management.managementapi.dto.employee.EmployeeUpdateRequestDTO;
import com.management.managementapi.dto.employee.SiteManagerCreateRequestDTO;
import com.management.managementapi.dto.error.ErrorCode;
import com.management.managementapi.exeption.BusinessException;
import com.management.managementapi.model.enums.ProfileRole;
import com.management.managementapi.service.ProfileService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.AuditorAware;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * O gestor de obra é um perfil SITE_MANAGER <b>sem conta</b> (folha de caixa, fase 1). Só nasce por
 * {@code POST /employees/site-managers}; o convite, {@code /auth/admin/create}, o PUT e o PATCH de role
 * não o criam nem o desfazem, e os pickers de pessoas não o mostram.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SiteManagerCreationTest {

    @Mock private NamedParameterJdbcTemplate jdbc;
    @Mock private AuditorAware<UUID> auditorAware;
    @Mock private ProfileService profileService;

    private static final UUID ALVO = UUID.randomUUID();

    private EmployeeServiceImpl service() {
        return new EmployeeServiceImpl(jdbc, auditorAware, profileService);
    }

    @Test
    @DisplayName("createSiteManager insere um perfil SITE_MANAGER sem auth_user_id")
    void createInsertsProfileWithoutAccount() {
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(UUID.class))).thenReturn(ALVO);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<SqlParameterSource> params = ArgumentCaptor.forClass(SqlParameterSource.class);
        try {
            service().createSiteManager(new SiteManagerCreateRequestDTO("  Pedro Gomes ", " "));
        } catch (Exception ignoreGetByIdFailure) {
            // getById() a seguir ao insert usa um caminho do jdbc que este teste não stuba.
        }

        verify(jdbc).queryForObject(sql.capture(), params.capture(), eq(UUID.class));
        assertThat(sql.getValue()).contains("'SITE_MANAGER'").doesNotContain("auth_user_id");
        assertThat(params.getValue().getValue("name")).isEqualTo("Pedro Gomes");
        assertThat(params.getValue().getValue("phone")).isNull();
    }

    @Test
    @DisplayName("convite e /auth/admin/create recusam SITE_MANAGER; as outras roles passam")
    void accountRolesRefuseSiteManager() {
        assertThatThrownBy(() -> SiteManagerRoleGuard.requireAccountRole(ProfileRole.SITE_MANAGER))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROFILE_SITE_MANAGER_ROLE_LOCKED);

        for (ProfileRole role : new ProfileRole[] {ProfileRole.ADMIN, ProfileRole.EMPLOYEE, ProfileRole.ACCOUNTANT}) {
            assertThatCode(() -> SiteManagerRoleGuard.requireAccountRole(role)).doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("PATCH de role recusa passar alguém a SITE_MANAGER, sem escrever nada")
    void patchRoleRefusesBecomingSiteManager() {
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(String.class))).thenReturn("EMPLOYEE");

        assertThatThrownBy(() -> service().updateRole(ALVO, new EmployeeRolePatchRequestDTO("SITE_MANAGER")))
                .isInstanceOf(BusinessException.class);
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    @DisplayName("PATCH de role recusa tirar um gestor de obra de SITE_MANAGER")
    void patchRoleRefusesLeavingSiteManager() {
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(String.class))).thenReturn("SITE_MANAGER");

        assertThatThrownBy(() -> service().updateRole(ALVO, new EmployeeRolePatchRequestDTO("ADMIN")))
                .isInstanceOf(BusinessException.class);
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    @DisplayName("PUT recusa mudar a role de um gestor, mas edita-lhe nome e telefone com a mesma role")
    @SuppressWarnings("unchecked")
    void putKeepsSiteManagerRole() {
        when(jdbc.queryForObject(anyString(), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenReturn(new Object[] {null, null, "SITE_MANAGER"});

        assertThatThrownBy(() -> service().update(ALVO,
                new EmployeeUpdateRequestDTO("Pedro Gomes", null, null, "EMPLOYEE")))
                .isInstanceOf(BusinessException.class);
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));

        when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenReturn(1);
        try {
            service().update(ALVO, new EmployeeUpdateRequestDTO("Pedro G.", null, "912345678", "SITE_MANAGER"));
        } catch (Exception ignoreGetByIdFailure) {
            // getById() a seguir ao update não está stubado.
        }
        verify(jdbc).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    @DisplayName("os pickers de pessoas (/employees/assignable) não mostram gestores de obra")
    @SuppressWarnings("unchecked")
    void assignableExcludesSiteManagers() {
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        service().listAssignable();

        verify(jdbc).query(sql.capture(), any(SqlParameterSource.class), any(RowMapper.class));
        assertThat(sql.getValue()).contains("<> 'SITE_MANAGER'");
    }
}
