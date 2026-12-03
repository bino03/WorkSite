package com.management.managementapi.dto.attendance.response;

/**
 * O que o /picar oferece. {@code gpsAvailable}: há pelo menos uma obra aberta com a
 * picagem por localização ligada e coordenadas — sem isso o botão não aparece.
 */
public record ClockOptionsDTO(boolean gpsAvailable) {}
