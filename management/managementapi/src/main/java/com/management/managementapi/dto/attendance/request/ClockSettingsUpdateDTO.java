package com.management.managementapi.dto.attendance.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Como a obra aceita picagens. O raio vai sempre, mesmo com o GPS desligado: é o que
 * fica gravado para quando se voltar a ligar. Os limites são os do check da V57.
 */
public record ClockSettingsUpdateDTO(
        @NotNull Boolean qrEnabled,
        @NotNull Boolean gpsEnabled,
        @NotNull @Min(25) @Max(1000) Integer gpsRadiusM
) {}
