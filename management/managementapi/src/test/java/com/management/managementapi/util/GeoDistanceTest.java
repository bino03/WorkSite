package com.management.managementapi.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GeoDistanceTest {

    @Test
    @DisplayName("Lisboa–Porto dá ~274 km (±0,5%)")
    void lisboaPorto() {
        int meters = GeoDistance.meters(38.7223, -9.1393, 41.1579, -8.6291);
        assertThat((double) meters).isCloseTo(274_000, within(274_000 * 0.005));
    }

    @Test
    @DisplayName("o mesmo ponto está a 0 m")
    void mesmoPonto() {
        BigDecimal lat = new BigDecimal("41.295900");
        BigDecimal lng = new BigDecimal("-7.746400");
        assertThat(GeoDistance.meters(lat, lng, lat, lng)).isZero();
    }

    @Test
    @DisplayName("à escala de uma obra: 0,001° de latitude são ~111 m")
    void escalaDeObra() {
        assertThat(GeoDistance.meters(41.2959, -7.7464, 41.2969, -7.7464)).isBetween(110, 112);
    }
}
