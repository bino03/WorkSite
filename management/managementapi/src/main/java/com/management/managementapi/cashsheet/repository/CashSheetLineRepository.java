package com.management.managementapi.cashsheet.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.management.managementapi.cashsheet.model.CashSheetLine;

@Repository
public interface CashSheetLineRepository extends JpaRepository<CashSheetLine, UUID> {

    List<CashSheetLine> findBySheetIdOrderBySpentOnAscCreatedAtAsc(UUID sheetId);

    List<CashSheetLine> findBySheetIdIn(Collection<UUID> sheetIds);

    Optional<CashSheetLine> findByInvoiceId(UUID invoiceId);

    Optional<CashSheetLine> findByPaymentId(UUID paymentId);

    List<CashSheetLine> findByPaymentIdIn(Collection<UUID> paymentIds);
}
