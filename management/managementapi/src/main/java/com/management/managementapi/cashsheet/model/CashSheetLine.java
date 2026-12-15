package com.management.managementapi.cashsheet.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.management.managementapi.model.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Uma despesa da folha. Sem obra ({@code enterpriseId} nulo) é despesa da empresa. Pode ser
 * associada a uma fatura, que fica paga pelo {@code payment} que a associação cria.
 */
@Entity
@Table(name = "cash_sheet_line", schema = "worksite")
@Getter
@Setter
public class CashSheetLine extends BaseEntity {

    @Column(name = "sheet_id", nullable = false)
    private UUID sheetId;

    @Column(name = "spent_on", nullable = false)
    private LocalDate spentOn;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "enterprise_id")
    private UUID enterpriseId;

    /** O lote. */
    @Column(name = "budget_id")
    private UUID budgetId;

    @Column(name = "amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(name = "invoice_id")
    private UUID invoiceId;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "registered_by")
    private UUID registeredBy;
}
