package edu.campusshield.repository;

import edu.campusshield.domain.entity.ReportAccessTokenEntity;
import java.time.OffsetDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportAccessTokenRepository extends JpaRepository<ReportAccessTokenEntity, String> {

    @Modifying
    @Query("""
            UPDATE ReportAccessTokenEntity t
            SET t.lastUsedAt = :now, t.useCount = t.useCount + 1
            WHERE t.tokenHash = :tokenHash
            """)
    void recordUse(@Param("tokenHash") String tokenHash, @Param("now") OffsetDateTime now);
}
