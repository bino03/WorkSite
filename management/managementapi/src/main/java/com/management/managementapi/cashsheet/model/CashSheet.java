package com.management.managementapi.cashsheet.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.management.managementapi.model.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A folha de caixa de um gestor de obra, numerada por gestor e ano ({@code PG 2026/03}).
 * O saldo é derivado das linhas e entradas; só ao fechar se grava em {@link #closingBalance},
 * que passa a ser o {@link #openingBalance} ("Transporte") da folha seguinte.
 */
@Entity
@Table(name = "cash_sheet", schema = "worksite")
@Getter
@Setter
public class CashSheet extends BaseEntity {

    /** Perfil {@code SITE_MANAGER}. */
    @Column(name = "manager_id", nullable = false)
    private UUID managerId;

    @Column(name = "year", nullable = false)
    private int year;

    @Column(name = "number", nullable = false)
    private int number;

    @Column(name = "opening_balance", precision = 14, scale = 2, nullable = false)
    private BigDecimal openingBalance = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "worksite.cash_sheet_status")
    private CashSheetStatus status = CashSheetStatus.OPEN;

    @Column(name = "closing_balance", precision = 14, scale = 2)
    private BigDecimal closingBalance;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    /** "Verificou" no papel. */
    @Column(name = "closed_by")
    private UUID closedBy;

    @Column(name = "notes")
    private String notes;

    public boolean isOpen() {
        return status == CashSheetStatus.OPEN;
    }
}
