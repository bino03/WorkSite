package com.management.managementapi.cashsheet.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.management.managementapi.cashsheet.model.CashSheetStatus;

/**
 * Uma folha na lista. {@code label} é o nº como no nome do ficheiro em papel ({@code PG 2026/03});
 * o período é a data mínima e máxima das despesas (nulo sem despesas).
 * {@code balance} = transporte + entradas − despesas.
 */
public record CashSheetSummaryDTO(
        UUID id,
        String label,
        UUID managerId,
        String managerName,
        int year,
        int number,
        LocalDate periodFrom,
        LocalDate periodTo,
        BigDecimal openingBalance,
        BigDecimal totalTopUps,
        BigDecimal totalExpenses,
        BigDecimal balance,
        CashSheetStatus status,
        OffsetDateTime closedAt
) {}
