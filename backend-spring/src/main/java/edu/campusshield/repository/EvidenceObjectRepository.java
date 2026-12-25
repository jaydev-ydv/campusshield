package edu.campusshield.repository;

import edu.campusshield.domain.entity.EvidenceObjectEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EvidenceObjectRepository extends JpaRepository<EvidenceObjectEntity, UUID> {

    Optional<EvidenceObjectEntity> findByEvidenceIdAndIsPurgedFalse(UUID evidenceId);

    List<EvidenceObjectEntity> findByReportIdAndIsPurgedFalseOrderByUploadedAtAsc(UUID reportId);

    long countByReportIdAndIsPurgedFalse(UUID reportId);

    @Query("""
            SELECT e.reportId, count(e) FROM EvidenceObjectEntity e
            WHERE e.reportId IN :reportIds AND e.isPurged = false
            GROUP BY e.reportId
            """)
    List<Object[]> countActiveByReportIds(@Param("reportIds") Collection<UUID> reportIds);
}
