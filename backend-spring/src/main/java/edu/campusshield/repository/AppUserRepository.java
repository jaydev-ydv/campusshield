package edu.campusshield.repository;

import edu.campusshield.domain.entity.AppUserEntity;
import edu.campusshield.domain.enums.UserRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUserEntity, UUID> {

    Optional<AppUserEntity> findByFirebaseUid(String firebaseUid);

    @Query("SELECT u FROM AppUserEntity u WHERE lower(u.institutionalEmail) = lower(:email)")
    Optional<AppUserEntity> findByEmailIgnoreCase(@Param("email") String email);

    List<AppUserEntity> findByRoleInAndIsActiveTrue(List<UserRole> roles);
}
