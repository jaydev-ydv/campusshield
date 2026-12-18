package edu.campusshield.repository;

import edu.campusshield.domain.entity.CaseStatusHistoryEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseStatusHistoryRepository extends JpaRepository<CaseStatusHistoryEntity, Long> {

    List<CaseStatusHistoryEntity> findByReportIdOrderByChangedAtAsc(UUID reportId);

    List<CaseStatusHistoryEntity> findByReportIdAndVisibleToReporterTrueOrderByChangedAtAsc(UUID reportId);
}
