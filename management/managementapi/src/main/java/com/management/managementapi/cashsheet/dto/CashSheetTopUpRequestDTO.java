package com.management.managementapi.cashsheet.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.management.managementapi.enterprises.model.enums.PaymentMethod;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Uma entrada de dinheiro para o gestor (a "Reposição de caixa" do papel). */
public record CashSheetTopUpRequestDTO(
        @NotNull(message = "A data é obrigatória") LocalDate receivedOn,
        @NotNull(message = "O método é obrigatório") PaymentMethod method,
        @NotNull(message = "O valor é obrigatório")
        @Positive(message = "O valor tem de ser positivo")
        @Digits(integer = 12, fraction = 2, message = "Valor inválido") BigDecimal amount,
        @Size(max = 120, message = "Banco demasiado longo") String bank,
        @Size(max = 120, message = "Número demasiado longo") String reference,
        @Size(max = 1000, message = "Notas demasiado longas") String notes
) {}
