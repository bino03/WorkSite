package com.management.managementapi.cashsheet.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Abrir a próxima folha de um gestor de obra. */
public record CashSheetCreateRequestDTO(
        @NotNull(message = "Escolhe o gestor de obra") UUID managerId
) {}
