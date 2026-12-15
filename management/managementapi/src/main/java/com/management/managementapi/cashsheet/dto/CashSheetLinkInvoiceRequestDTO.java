package com.management.managementapi.cashsheet.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record CashSheetLinkInvoiceRequestDTO(@NotNull UUID invoiceId) {}
