package com.management.managementapi.dto.attendance.response;

import java.util.UUID;

/**
 * Os métodos de picagem de uma obra. {@code hasCoordinates} diz se a localização da obra
 * tem latitude e longitude — sem elas o GPS não se pode ligar ({@code ATT_031}).
 */
public record ClockSettingsDTO(
        UUID enterpriseId,
        boolean qrEnabled,
        boolean gpsEnabled,
        int gpsRadiusM,
        boolean hasCoordinates
) {}
