package edu.campusshield.repository;

import edu.campusshield.domain.entity.SystemPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemPolicyRepository extends JpaRepository<SystemPolicyEntity, String> {
}
