package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.LocationResolution;
import edu.campusshield.domain.enums.LocationSignalSource;
import edu.campusshield.domain.enums.PgEnumTypes.LocationResolutionType;
import edu.campusshield.domain.enums.PgEnumTypes.LocationSignalSourceType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "report_location_detail", schema = "core")
public class ReportLocationDetailEntity {

    @Id
    @Column(name = "report_id", nullable = false, updatable = false)
    private UUID reportId;

    @Type(LocationResolutionType.class)
    @Column(name = "resolution", nullable = false)
    private LocationResolution resolution;

    @Type(LocationSignalSourceType.class)
    @Column(name = "source", nullable = false)
    private LocationSignalSource source;

    @Column(name = "signal_latitude", precision = 9, scale = 6)
    private BigDecimal signalLatitude;

    @Column(name = "signal_longitude", precision = 9, scale = 6)
    private BigDecimal signalLongitude;

    @Column(name = "distance_m")
    private Integer distanceM;

    @Column(name = "signal_accuracy_m", precision = 8, scale = 2)
    private BigDecimal signalAccuracyM;

    @Column(name = "signal_captured_at")
    private OffsetDateTime signalCapturedAt;

    @Column(name = "conflict_note")
    private String conflictNote;

    @Column(name = "resolved_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime resolvedAt;

    public UUID getReportId() {
        return reportId;
    }

    public void setReportId(UUID reportId) {
        this.reportId = reportId;
    }

    public LocationResolution getResolution() {
        return resolution;
    }

    public void setResolution(LocationResolution resolution) {
        this.resolution = resolution;
    }

    public LocationSignalSource getSource() {
        return source;
    }

    public void setSource(LocationSignalSource source) {
        this.source = source;
    }

    public BigDecimal getSignalLatitude() {
        return signalLatitude;
    }

    public void setSignalLatitude(BigDecimal signalLatitude) {
        this.signalLatitude = signalLatitude;
    }

    public BigDecimal getSignalLongitude() {
        return signalLongitude;
    }

    public void setSignalLongitude(BigDecimal signalLongitude) {
        this.signalLongitude = signalLongitude;
    }

    public Integer getDistanceM() {
        return distanceM;
    }

    public void setDistanceM(Integer distanceM) {
        this.distanceM = distanceM;
    }

    public BigDecimal getSignalAccuracyM() {
        return signalAccuracyM;
    }

    public void setSignalAccuracyM(BigDecimal signalAccuracyM) {
        this.signalAccuracyM = signalAccuracyM;
    }

    public OffsetDateTime getSignalCapturedAt() {
        return signalCapturedAt;
    }

    public void setSignalCapturedAt(OffsetDateTime signalCapturedAt) {
        this.signalCapturedAt = signalCapturedAt;
    }

    public String getConflictNote() {
        return conflictNote;
    }

    public void setConflictNote(String conflictNote) {
        this.conflictNote = conflictNote;
    }
}
