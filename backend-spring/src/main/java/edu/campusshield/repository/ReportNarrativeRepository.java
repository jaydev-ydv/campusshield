package edu.campusshield.repository;

import edu.campusshield.domain.entity.ReportNarrativeEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportNarrativeRepository extends JpaRepository<ReportNarrativeEntity, UUID> {
}
