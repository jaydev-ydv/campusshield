package edu.campusshield.repository;

import edu.campusshield.domain.entity.ReportAttributionEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportAttributionRepository extends JpaRepository<ReportAttributionEntity, UUID> {
    long countByUserId(UUID userId);
}
