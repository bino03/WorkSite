package com.management.managementapi.dto.attendance.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * A posição que o telemóvel deu no instante em que o funcionário carregou no botão.
 * {@code accuracyM} é o raio de incerteza que o browser declara (arredondado para cima);
 * acima de 10 km já não é uma posição, é um palpite.
 */
public record GpsPositionDTO(
        @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @NotNull @Positive @Max(10000) Integer accuracyM
) {}
