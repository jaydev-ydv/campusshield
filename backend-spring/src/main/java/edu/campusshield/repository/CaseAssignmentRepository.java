package edu.campusshield.repository;

import edu.campusshield.domain.entity.CaseAssignmentEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CaseAssignmentRepository extends JpaRepository<CaseAssignmentEntity, Long> {

    Optional<CaseAssignmentEntity> findByReportIdAndIsActiveTrue(UUID reportId);

    boolean existsByReportIdAndIsActiveTrue(UUID reportId);

    @Query("""
            SELECT DISTINCT a.reportId FROM CaseAssignmentEntity a
            WHERE a.reportId IN :reportIds AND a.isActive = true
            """)
    List<UUID> findAssignedReportIds(@Param("reportIds") Collection<UUID> reportIds);
}
