package edu.campusshield.repository;

import edu.campusshield.domain.entity.EvidenceObjectEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceObjectRepository extends JpaRepository<EvidenceObjectEntity, UUID> {

    Optional<EvidenceObjectEntity> findByEvidenceIdAndIsPurgedFalse(UUID evidenceId);

    List<EvidenceObjectEntity> findByReportIdAndIsPurgedFalseOrderByUploadedAtAsc(UUID reportId);

    long countByReportIdAndIsPurgedFalse(UUID reportId);
}
