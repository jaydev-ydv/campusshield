package edu.campusshield.repository;

import edu.campusshield.domain.entity.CampusLocationEntity;
import edu.campusshield.domain.enums.CoordinateStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CampusLocationRepository extends JpaRepository<CampusLocationEntity, Integer> {

    @Query("""
            SELECT l FROM CampusLocationEntity l
            LEFT JOIN FETCH l.zone
            WHERE (l.isActive = true OR (l.coordinateStatus = :provisional AND l.latitude IS NOT NULL AND l.longitude IS NOT NULL))
              AND (:locationType IS NULL OR l.locationType = :locationType)
            ORDER BY l.name ASC
            """)
    List<CampusLocationEntity> findActiveLocations(
            @Param("provisional") CoordinateStatus provisional,
            @Param("locationType") String locationType);

    @Query("""
            SELECT l FROM CampusLocationEntity l
            LEFT JOIN FETCH l.zone
            WHERE l.locationId = :locationId
              AND (l.isActive = true OR (l.coordinateStatus = :provisional AND l.latitude IS NOT NULL AND l.longitude IS NOT NULL))
            """)
    Optional<CampusLocationEntity> findActiveById(
            @Param("locationId") Integer locationId,
            @Param("provisional") CoordinateStatus provisional);

    Optional<CampusLocationEntity> findByCode(String code);
}
