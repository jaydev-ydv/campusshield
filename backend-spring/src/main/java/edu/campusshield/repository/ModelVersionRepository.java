package edu.campusshield.repository;

import edu.campusshield.domain.entity.ModelVersionEntity;
import edu.campusshield.domain.enums.MlTask;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModelVersionRepository extends JpaRepository<ModelVersionEntity, UUID> {

    Optional<ModelVersionEntity> findByTaskAndIsActiveTrue(MlTask task);

    Optional<ModelVersionEntity> findByNameAndVersion(String name, String version);
}
