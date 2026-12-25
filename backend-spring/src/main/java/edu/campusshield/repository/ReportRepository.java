package edu.campusshield.repository;

import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.domain.enums.UserRole;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<ReportEntity, UUID> {

    Optional<ReportEntity> findByPublicRef(String publicRef);

    boolean existsByPublicRef(String publicRef);

    @EntityGraph(attributePaths = {"category", "location", "location.zone"})
    @Query("""
            SELECT r FROM ReportEntity r
            JOIN ReportAttributionEntity a ON a.reportId = r.reportId
            WHERE a.userId = :userId
            ORDER BY r.submittedAt DESC
            """)
    List<ReportEntity> findOwnedByUser(@Param("userId") UUID userId, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "location", "location.zone"})
    @Query("""
            SELECT r FROM ReportEntity r
            LEFT JOIN ReportCategoryEntity c ON c.categoryId = r.declaredCategoryId
            WHERE r.currentStatus NOT IN :closedStatuses
              AND (:isAdmin = true OR c.routesToRole = :role OR r.isEmergency = true)
              AND (:hasStatusFilter = false OR r.currentStatus IN :statuses)
            ORDER BY r.isEmergency DESC, r.isOngoing DESC, r.submittedAt DESC
            """)
    List<ReportEntity> findVisibleIncidents(
            @Param("role") UserRole role,
            @Param("isAdmin") boolean isAdmin,
            @Param("closedStatuses") Collection<ReportStatus> closedStatuses,
            @Param("hasStatusFilter") boolean hasStatusFilter,
            @Param("statuses") Collection<ReportStatus> statuses,
            Pageable pageable);

    @EntityGraph(attributePaths = {"category", "location", "location.zone"})
    @Query("""
            SELECT r FROM ReportEntity r
            LEFT JOIN ReportCategoryEntity c ON c.categoryId = r.declaredCategoryId
            WHERE r.currentStatus NOT IN :closedStatuses
              AND (:isAdmin = true OR c.routesToRole = :role OR r.isEmergency = true)
              AND (:hasStatusFilter = false OR r.currentStatus IN :statuses)
            ORDER BY r.submittedAt DESC
            """)
    List<ReportEntity> findVisibleIncidentsRecent(
            @Param("role") UserRole role,
            @Param("isAdmin") boolean isAdmin,
            @Param("closedStatuses") Collection<ReportStatus> closedStatuses,
            @Param("hasStatusFilter") boolean hasStatusFilter,
            @Param("statuses") Collection<ReportStatus> statuses,
            Pageable pageable);

    @Query("""
            SELECT r.reportId FROM ReportEntity r
            LEFT JOIN ReportCategoryEntity c ON c.categoryId = r.declaredCategoryId
            WHERE r.currentStatus NOT IN :closedStatuses
              AND (:isAdmin = true OR c.routesToRole = :role OR r.isEmergency = true)
              AND (:hasStatusFilter = false OR r.currentStatus IN :statuses)
            ORDER BY r.isEmergency DESC, r.isOngoing DESC, r.submittedAt DESC
            """)
    List<UUID> findVisibleIncidentIds(
            @Param("role") UserRole role,
            @Param("isAdmin") boolean isAdmin,
            @Param("closedStatuses") Collection<ReportStatus> closedStatuses,
            @Param("hasStatusFilter") boolean hasStatusFilter,
            @Param("statuses") Collection<ReportStatus> statuses,
            Pageable pageable);

    @Query("""
            SELECT count(r) FROM ReportEntity r
            LEFT JOIN ReportCategoryEntity c ON c.categoryId = r.declaredCategoryId
            WHERE r.currentStatus NOT IN :closedStatuses
              AND (:isAdmin = true OR c.routesToRole = :role OR r.isEmergency = true)
              AND (:hasStatusFilter = false OR r.currentStatus IN :statuses)
            """)
    long countVisibleIncidents(
            @Param("role") UserRole role,
            @Param("isAdmin") boolean isAdmin,
            @Param("closedStatuses") Collection<ReportStatus> closedStatuses,
            @Param("hasStatusFilter") boolean hasStatusFilter,
            @Param("statuses") Collection<ReportStatus> statuses);

    @Query("""
            SELECT count(r) FROM ReportEntity r
            WHERE r.locationId = :locationId
              AND r.reportId <> :excludeReportId
              AND r.submittedAt >= :since
              AND r.currentStatus NOT IN :closedStatuses
            """)
    long countRecentOpenAtLocation(
            @Param("locationId") Integer locationId,
            @Param("excludeReportId") UUID excludeReportId,
            @Param("since") OffsetDateTime since,
            @Param("closedStatuses") Collection<ReportStatus> closedStatuses);
}
