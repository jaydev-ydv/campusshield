package edu.campusshield.repository;

import edu.campusshield.domain.entity.EmergencyDispatchEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmergencyDispatchRepository extends JpaRepository<EmergencyDispatchEntity, UUID> {

    Optional<EmergencyDispatchEntity> findTopByReportIdOrderByRaisedAtDesc(UUID reportId);

    List<EmergencyDispatchEntity> findByReportIdInOrderByRaisedAtDesc(Collection<UUID> reportIds);
}
