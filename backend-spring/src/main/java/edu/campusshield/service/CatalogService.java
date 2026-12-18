package edu.campusshield.service;

import edu.campusshield.domain.entity.CampusLocationEntity;
import edu.campusshield.domain.entity.ReportCategoryEntity;
import edu.campusshield.domain.enums.CoordinateStatus;
import edu.campusshield.domain.enums.ReportKind;
import edu.campusshield.repository.CampusLocationRepository;
import edu.campusshield.repository.ReportCategoryRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private final CampusLocationRepository locationRepository;
    private final ReportCategoryRepository categoryRepository;

    public CatalogService(
            CampusLocationRepository locationRepository,
            ReportCategoryRepository categoryRepository) {
        this.locationRepository = locationRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<CampusLocationEntity> listLocations(String locationType) {
        String filter = (locationType != null && !locationType.isBlank()) ? locationType : null;
        return locationRepository.findActiveLocations(CoordinateStatus.PROVISIONAL, filter);
    }

    @Transactional(readOnly = true)
    public List<ReportCategoryEntity> listCategories(ReportKind kind) {
        if (kind == null) {
            return categoryRepository.findByIsActiveTrueOrderByKindAscLabelAsc();
        }
        return categoryRepository.findByIsActiveTrueAndKindOrderByKindAscLabelAsc(kind);
    }
}
