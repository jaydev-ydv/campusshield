package edu.campusshield.repository;

import edu.campusshield.domain.entity.ReportLinkEntity;
import edu.campusshield.domain.enums.LinkReview;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportLinkRepository extends JpaRepository<ReportLinkEntity, Long> {

    Optional<ReportLinkEntity> findByReportIdAAndReportIdB(UUID reportIdA, UUID reportIdB);

    @Query("""
            SELECT l FROM ReportLinkEntity l
            WHERE (l.reportIdA = :reportId OR l.reportIdB = :reportId)
              AND l.reviewState <> :rejected
            ORDER BY l.similarity DESC
            """)
    List<ReportLinkEntity> findActiveLinksForReport(
            @Param("reportId") UUID reportId,
            @Param("rejected") LinkReview rejected);
}
