package com.management.managementapi.model.attendance;

import com.management.managementapi.enterprises.model.Enterprise;
import com.management.managementapi.model.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * que métodos de picagem uma obra aceita (V57). Sem linha, a obra fica com os
 * valores de {@link #defaultsFor}: QR ligado, GPS desligado — o comportamento de
 * antes de haver configuração. O centro do raio é a localização da obra, não um
 * ponto daqui: dois pontos divergiriam.
 */
@Entity
@Table(name = "enterprise_clock_settings", schema = "attendance")
public class EnterpriseClockSettings extends BaseEntity {

    public static final int DEFAULT_RADIUS_M = 100;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enterprise_id", nullable = false, unique = true)
    private Enterprise enterprise;

    @Column(name = "qr_enabled", nullable = false)
    private boolean qrEnabled = true;

    @Column(name = "gps_enabled", nullable = false)
    private boolean gpsEnabled = false;

    @Column(name = "gps_radius_m", nullable = false)
    private int gpsRadiusM = DEFAULT_RADIUS_M;

    /** A configuração que uma obra sem linha tem; não é gravada. */
    public static EnterpriseClockSettings defaultsFor(Enterprise enterprise) {
        EnterpriseClockSettings settings = new EnterpriseClockSettings();
        settings.setEnterprise(enterprise);
        return settings;
    }

    public Enterprise getEnterprise() { return enterprise; }
    public void setEnterprise(Enterprise enterprise) { this.enterprise = enterprise; }

    public boolean isQrEnabled() { return qrEnabled; }
    public void setQrEnabled(boolean qrEnabled) { this.qrEnabled = qrEnabled; }

    public boolean isGpsEnabled() { return gpsEnabled; }
    public void setGpsEnabled(boolean gpsEnabled) { this.gpsEnabled = gpsEnabled; }

    public int getGpsRadiusM() { return gpsRadiusM; }
    public void setGpsRadiusM(int gpsRadiusM) { this.gpsRadiusM = gpsRadiusM; }
}
