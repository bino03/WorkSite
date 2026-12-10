package com.management.managementapi.cashsheet.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Uma despesa. {@code enterpriseName} nulo = despesa da empresa. {@code budgetName} só vem quando a
 * obra tem mais de um lote (a regra da pesquisa global de faturas), para se escrever
 * {@code Obra - Lote X}.
 *
 * <p>Com fatura associada, o que se mostra e imprime é a obra e o lote <b>da fatura</b>
 * ({@code invoiceEnterpriseName}, {@code invoiceBudgetName} — a mesma regra do lote); os campos da
 * linha ficam como o gestor os escreveu.
 */
public record CashSheetLineDTO(
        UUID id,
        LocalDate spentOn,
        String description,
        UUID enterpriseId,
        String enterpriseName,
        UUID budgetId,
        String budgetName,
        BigDecimal amount,
        UUID invoiceId,
        String invoiceNumber,
        String invoiceEnterpriseName,
        String invoiceBudgetName,
        UUID paymentId
) {}
