package edu.campusshield.repository;

import edu.campusshield.domain.entity.SubmissionQuotaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionQuotaRepository
        extends JpaRepository<SubmissionQuotaEntity, SubmissionQuotaEntity.QuotaId> {
}
