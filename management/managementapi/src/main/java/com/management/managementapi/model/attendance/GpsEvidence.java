package com.management.managementapi.model.attendance;

import java.math.BigDecimal;

/**
 * Onde estava o telemóvel quando picou por localização (V57): a posição (6 casas, como a
 * coluna), a precisão que o GPS declarou e a distância ao centro da obra, em metros.
 */
public record GpsEvidence(BigDecimal latitude, BigDecimal longitude, int accuracyM, int distanceM) {}
