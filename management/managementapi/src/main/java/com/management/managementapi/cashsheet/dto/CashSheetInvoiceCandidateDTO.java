package com.management.managementapi.cashsheet.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Uma fatura que pode pagar uma despesa da folha: líquido igual ao valor da despesa, sem
 * pagamentos, não ligada a outra despesa. {@code sameEnterprise} = da obra da despesa (vêm
 * primeiro); a fatura pode não ter obra (quarentena, empresa).
 */
public record CashSheetInvoiceCandidateDTO(
        UUID invoiceId,
        String invoiceNumber,
        LocalDate invoiceDate,
        String supplierName,
        UUID enterpriseId,
        String enterpriseName,
        String budgetName,
        BigDecimal netAmount,
        boolean sameEnterprise
) {}
