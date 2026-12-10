package com.management.managementapi.cashsheet.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * A folha com despesas e entradas. {@code first}: é a primeira do gestor (só aí se edita o
 * transporte). {@code last}: é a última (só essa se reabre). {@code closedByName}: o "Verificou".
 */
public record CashSheetDetailDTO(
        CashSheetSummaryDTO summary,
        BigDecimal closingBalance,
        String closedByName,
        String notes,
        boolean first,
        boolean last,
        List<CashSheetLineDTO> lines,
        List<CashSheetTopUpDTO> topUps
) {}
