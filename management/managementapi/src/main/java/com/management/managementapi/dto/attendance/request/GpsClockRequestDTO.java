package com.management.managementapi.dto.attendance.request;

import java.math.BigDecimal;
import java.util.UUID;

import com.management.managementapi.model.enums.TimeDirection;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * picar por localização. A obra é a que o funcionário escolheu no preview; a posição é
 * a do preview (se tiver até 60 s) ou uma nova. O backend volta a calcular tudo — nunca
 * confia num "estava dentro" vindo do cliente. {@code direction} como no QR ({@code ATT_023}).
 */
public record GpsClockRequestDTO(
        @NotNull UUID enterpriseId,
        @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @NotNull @Positive @Max(10000) Integer accuracyM,
        @NotNull TimeDirection direction
) {
    public GpsPositionDTO position() {
        return new GpsPositionDTO(latitude, longitude, accuracyM);
    }
}
