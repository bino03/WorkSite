package com.management.managementapi.cashsheet.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

/**
 * Campos nulos ficam como estão. {@code openingBalance} ("Transporte") só na primeira folha do
 * gestor — as outras herdam o saldo da anterior (CASH_014). Pode ser negativo: o gestor pode ter
 * adiantado dinheiro dele.
 */
public record CashSheetPatchRequestDTO(
        @Digits(integer = 12, fraction = 2, message = "Valor inválido") BigDecimal openingBalance,
        @Size(max = 2000, message = "Notas demasiado longas") String notes
) {}
