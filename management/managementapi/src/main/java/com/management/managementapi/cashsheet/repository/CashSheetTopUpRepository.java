package com.management.managementapi.cashsheet.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.management.managementapi.cashsheet.model.CashSheetTopUp;

@Repository
public interface CashSheetTopUpRepository extends JpaRepository<CashSheetTopUp, UUID> {

    List<CashSheetTopUp> findBySheetIdOrderByReceivedOnAscCreatedAtAsc(UUID sheetId);

    List<CashSheetTopUp> findBySheetIdIn(Collection<UUID> sheetIds);
}
