package com.management.managementapi.repository.attendance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.management.managementapi.model.attendance.EnterpriseClockSettings;

@Repository
public interface EnterpriseClockSettingsRepository extends JpaRepository<EnterpriseClockSettings, UUID> {

    Optional<EnterpriseClockSettings> findByEnterpriseId(UUID enterpriseId);

    /** As obras que aceitam picagem por localização — o universo da deteção pelo GPS. */
    @EntityGraph(attributePaths = { "enterprise" })
    List<EnterpriseClockSettings> findByGpsEnabledTrue();
}
