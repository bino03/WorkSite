package com.management.managementapi.cashsheet.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.management.managementapi.cashsheet.model.CashSheet;
import com.management.managementapi.cashsheet.model.CashSheetStatus;

@Repository
public interface CashSheetRepository extends JpaRepository<CashSheet, UUID> {

    /** Todas as folhas do gestor, da mais recente para a mais antiga. */
    List<CashSheet> findByManagerIdOrderByYearDescNumberDesc(UUID managerId);

    /** A última folha do gestor (a de maior ano e número). */
    Optional<CashSheet> findFirstByManagerIdOrderByYearDescNumberDesc(UUID managerId);

    boolean existsByManagerIdAndStatus(UUID managerId, CashSheetStatus status);

    /** O maior número já usado pelo gestor nesse ano (vazio se nenhum). */
    Optional<CashSheet> findFirstByManagerIdAndYearOrderByNumberDesc(UUID managerId, int year);

    List<CashSheet> findAllByOrderByYearDescNumberDesc();
}
