package edu.campusshield.repository;

import edu.campusshield.domain.entity.CaseAssignmentEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseAssignmentRepository extends JpaRepository<CaseAssignmentEntity, Long> {

    Optional<CaseAssignmentEntity> findByReportIdAndIsActiveTrue(UUID reportId);

    boolean existsByReportIdAndIsActiveTrue(UUID reportId);
}
