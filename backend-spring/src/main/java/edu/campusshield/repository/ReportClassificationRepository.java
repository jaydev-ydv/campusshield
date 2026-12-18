package edu.campusshield.repository;

import edu.campusshield.domain.entity.ReportClassificationEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportClassificationRepository extends JpaRepository<ReportClassificationEntity, Long> {

    Optional<ReportClassificationEntity> findByReportIdAndIsCurrentTrue(UUID reportId);

    @Modifying
    @Query("""
            UPDATE ReportClassificationEntity c
            SET c.isCurrent = false
            WHERE c.reportId = :reportId AND c.isCurrent = true
            """)
    void clearCurrentForReport(@Param("reportId") UUID reportId);
}
