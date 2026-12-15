package com.management.managementapi.cashsheet.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.management.managementapi.enterprises.model.enums.PaymentMethod;

public record CashSheetTopUpDTO(
        UUID id,
        LocalDate receivedOn,
        PaymentMethod method,
        BigDecimal amount,
        String bank,
        String reference,
        String notes
) {}
