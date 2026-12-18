package edu.campusshield.repository;

import edu.campusshield.domain.entity.PendingUploadEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PendingUploadRepository extends JpaRepository<PendingUploadEntity, UUID> {

    Optional<PendingUploadEntity> findByTokenHash(String tokenHash);
}
