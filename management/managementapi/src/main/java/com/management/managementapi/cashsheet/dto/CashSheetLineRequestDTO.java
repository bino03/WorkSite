package com.management.managementapi.cashsheet.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Uma despesa. Sem {@code enterpriseId} é despesa da empresa. Numa obra com mais de um lote o
 * lote é obrigatório (CASH_013); com um só, a app escolhe-o.
 */
public record CashSheetLineRequestDTO(
        @NotNull(message = "A data é obrigatória") LocalDate spentOn,
        @NotBlank(message = "A descrição é obrigatória")
        @Size(max = 500, message = "Descrição demasiado longa") String description,
        UUID enterpriseId,
        UUID budgetId,
        @NotNull(message = "O valor é obrigatório")
        @Positive(message = "O valor tem de ser positivo")
        @Digits(integer = 12, fraction = 2, message = "Valor inválido") BigDecimal amount,
        /** Só ao criar: associa logo esta fatura (e paga-a). Na edição é ignorado. */
        UUID invoiceId
) {}
