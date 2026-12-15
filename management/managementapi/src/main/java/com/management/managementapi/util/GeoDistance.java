package com.management.managementapi.util;

import java.math.BigDecimal;

/**
 * distância entre dois pontos GPS, pela fórmula de haversine (Terra esférica). Para os
 * raios da picagem (25-1000 m) o erro da esfera é de centímetros, muito abaixo do erro
 * do próprio GPS; não vale a pena o elipsoide.
 */
public final class GeoDistance {

    /** Raio médio da Terra (IUGG), em metros. */
    static final double EARTH_RADIUS_M = 6_371_008.8;

    private GeoDistance() {}

    /** Metros entre os dois pontos, arredondados ao metro. */
    public static int meters(BigDecimal lat1, BigDecimal lng1, BigDecimal lat2, BigDecimal lng2) {
        return meters(lat1.doubleValue(), lng1.doubleValue(), lat2.doubleValue(), lng2.doubleValue());
    }

    public static int meters(double lat1, double lng1, double lat2, double lng2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double deltaPhi = Math.toRadians(lat2 - lat1);
        double deltaLambda = Math.toRadians(lng2 - lng1);
        double a = Math.sin(deltaPhi / 2) * Math.sin(deltaPhi / 2)
                + Math.cos(phi1) * Math.cos(phi2) * Math.sin(deltaLambda / 2) * Math.sin(deltaLambda / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return (int) Math.round(EARTH_RADIUS_M * c);
    }
}
