package com.management.managementapi.cashsheet.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.management.managementapi.enterprises.model.ConstructionInvoice;

/**
 * Uma das últimas faturas carregadas que se podem associar a uma despesa nova. Traz a obra e o
 * lote para o formulário se preencher sozinho; {@code budgetId} só vem se o lote ainda existe.
 */
public record CashSheetRecentInvoiceDTO(
        UUID invoiceId,
        String invoiceNumber,
        LocalDate invoiceDate,
        String supplierName,
        String description,
        ConstructionInvoice.Scope scope,
        UUID enterpriseId,
        String enterpriseName,
        UUID budgetId,
        String budgetName,
        BigDecimal netAmount
) {}
