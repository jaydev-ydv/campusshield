package edu.campusshield.repository;

import edu.campusshield.domain.entity.ReportCategoryEntity;
import edu.campusshield.domain.enums.ReportKind;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportCategoryRepository extends JpaRepository<ReportCategoryEntity, Short> {

    List<ReportCategoryEntity> findByIsActiveTrueOrderByKindAscLabelAsc();

    List<ReportCategoryEntity> findByIsActiveTrueAndKindOrderByKindAscLabelAsc(ReportKind kind);

    Optional<ReportCategoryEntity> findByCategoryIdAndIsActiveTrue(Short categoryId);

    Optional<ReportCategoryEntity> findByCode(String code);
}
