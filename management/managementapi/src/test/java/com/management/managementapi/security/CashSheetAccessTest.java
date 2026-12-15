package com.management.managementapi.security;

import com.management.managementapi.cashsheet.controller.CashSheetController;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static com.management.managementapi.security.PreAuthorizeEvaluator.allows;
import static com.management.managementapi.security.PreAuthorizeEvaluator.endpoints;
import static com.management.managementapi.security.PreAuthorizeEvaluator.expressionOf;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * As folhas de caixa são só do ADMIN (notes/roadmap/folha-de-caixa.md): nem a contabilidade nem
 * a malta da obra. O package {@code cashsheet} fica fora do {@code WorksEndpointsRoleGuardTest}
 * de propósito; este teste guarda o contrário — que nenhum endpoint dele abre a outra role.
 */
class CashSheetAccessTest {

    @Test
    void everyCashSheetEndpointIsAdminOnly() {
        List<Method> methods = endpoints(CashSheetController.class);
        assertThat(methods).hasSizeGreaterThanOrEqualTo(11);

        for (Method method : methods) {
            assertThat(expressionOf(method)).as(method.getName()).isPresent();
            assertThat(allows("ADMIN", method, Map.of())).as(method.getName()).isTrue();
            for (String other : List.of("ACCOUNTANT", "EMPLOYEE", "SITE_MANAGER")) {
                assertThat(allows(other, method, Map.of())).as(method.getName() + " → " + other).isFalse();
            }
        }
    }
}
