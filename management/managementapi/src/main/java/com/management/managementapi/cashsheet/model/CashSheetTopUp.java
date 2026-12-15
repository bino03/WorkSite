package com.management.managementapi.cashsheet.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.management.managementapi.enterprises.model.enums.PaymentMethod;
import com.management.managementapi.model.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Dinheiro entregue ao gestor: a entrega inicial ou uma reposição de caixa. */
@Entity
@Table(name = "cash_sheet_top_up", schema = "worksite")
@Getter
@Setter
public class CashSheetTopUp extends BaseEntity {

    @Column(name = "sheet_id", nullable = false)
    private UUID sheetId;

    @Column(name = "received_on", nullable = false)
    private LocalDate receivedOn;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "method", nullable = false, columnDefinition = "worksite.payment_method")
    private PaymentMethod method;

    @Column(name = "amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal amount;

    /** "Banco" do papel. */
    @Column(name = "bank")
    private String bank;

    /** "Número" do papel. */
    @Column(name = "reference")
    private String reference;

    @Column(name = "notes")
    private String notes;

    @Column(name = "registered_by")
    private UUID registeredBy;
}
