package edu.campusshield.repository;

import edu.campusshield.domain.entity.ReportLocationDetailEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportLocationDetailRepository extends JpaRepository<ReportLocationDetailEntity, UUID> {
}
