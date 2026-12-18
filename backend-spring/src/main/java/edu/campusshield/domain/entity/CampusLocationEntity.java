package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.CoordinateStatus;
import edu.campusshield.domain.enums.PgEnumTypes.CoordinateStatusType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "campus_location", schema = "core")
public class CampusLocationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "location_id", nullable = false, updatable = false)
    private Integer locationId;

    @Column(name = "code", nullable = false)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "zone_id")
    private Integer zoneId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "zone_id", insertable = false, updatable = false)
    private CampusZoneEntity zone;

    @Column(name = "location_type")
    private String locationType;

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Type(CoordinateStatusType.class)
    @Column(name = "coordinate_status", nullable = false)
    private CoordinateStatus coordinateStatus = CoordinateStatus.REQUIRED;

    @Column(name = "coordinate_source")
    private String coordinateSource;

    @Column(name = "coordinate_captured_at")
    private OffsetDateTime coordinateCapturedAt;

    @Column(name = "is_indoor")
    private Boolean isIndoor;

    @Column(name = "has_lighting")
    private Boolean hasLighting;

    @Column(name = "has_cctv")
    private Boolean hasCctv;

    @Column(name = "footfall_band")
    private String footfallBand;

    @Column(name = "dispatch_note")
    private String dispatchNote;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    @Column(name = "is_synthetic", nullable = false)
    private boolean isSynthetic;

    public Integer getLocationId() {
        return locationId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public CampusZoneEntity getZone() {
        return zone;
    }

    public String getLocationType() {
        return locationType;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public CoordinateStatus getCoordinateStatus() {
        return coordinateStatus;
    }

    public String getCoordinateSource() {
        return coordinateSource;
    }

    public OffsetDateTime getCoordinateCapturedAt() {
        return coordinateCapturedAt;
    }

    public Boolean getIsIndoor() {
        return isIndoor;
    }

    public Boolean getHasLighting() {
        return hasLighting;
    }

    public Boolean getHasCctv() {
        return hasCctv;
    }

    public String getFootfallBand() {
        return footfallBand;
    }

    public String getDispatchNote() {
        return dispatchNote;
    }

    public boolean isActive() {
        return isActive;
    }

    public boolean isSynthetic() {
        return isSynthetic;
    }
}
