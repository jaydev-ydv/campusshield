package edu.campusshield.repository;

import edu.campusshield.domain.entity.RiskAssessmentEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RiskAssessmentRepository extends JpaRepository<RiskAssessmentEntity, Long> {

    Optional<RiskAssessmentEntity> findByReportIdAndIsCurrentTrue(UUID reportId);

    @Modifying
    @Query("""
            UPDATE RiskAssessmentEntity r
            SET r.isCurrent = false
            WHERE r.reportId = :reportId AND r.isCurrent = true
            """)
    void clearCurrentForReport(@Param("reportId") UUID reportId);
}
