package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.PgEnumTypes.StorageBackendType;
import edu.campusshield.domain.enums.StorageBackend;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "evidence_object", schema = "evidence")
public class EvidenceObjectEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "evidence_id", nullable = false, updatable = false)
    private UUID evidenceId;

    @Column(name = "report_id", nullable = false)
    private UUID reportId;

    @Type(StorageBackendType.class)
    @Column(name = "storage_backend", nullable = false)
    private StorageBackend storageBackend;

    @Column(name = "storage_path", nullable = false)
    private String storagePath;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "byte_size", nullable = false)
    private long byteSize;

    @Column(name = "sha256")
    private String sha256;

    @Column(name = "original_filename")
    private String originalFilename;

    @Column(name = "uploaded_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime uploadedAt;

    @Column(name = "retention_policy_key", insertable = false, updatable = false)
    private String retentionPolicyKey;

    @Column(name = "retention_days_applied", insertable = false, updatable = false)
    private Integer retentionDaysApplied;

    @Column(name = "retention_expires_at", insertable = false, updatable = false)
    private OffsetDateTime retentionExpiresAt;

    @Column(name = "is_purged", nullable = false)
    private boolean isPurged = false;

    @Column(name = "purged_at")
    private OffsetDateTime purgedAt;

    @Column(name = "purge_reason")
    private String purgeReason;

    @Column(name = "original_sha256")
    private String originalSha256;

    @Column(name = "metadata_stripped_at")
    private OffsetDateTime metadataStrippedAt;

    @Column(name = "image_width")
    private Integer imageWidth;

    @Column(name = "image_height")
    private Integer imageHeight;

    public UUID getEvidenceId() {
        return evidenceId;
    }

    public UUID getReportId() {
        return reportId;
    }

    public void setReportId(UUID reportId) {
        this.reportId = reportId;
    }

    public StorageBackend getStorageBackend() {
        return storageBackend;
    }

    public void setStorageBackend(StorageBackend storageBackend) {
        this.storageBackend = storageBackend;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public long getByteSize() {
        return byteSize;
    }

    public void setByteSize(long byteSize) {
        this.byteSize = byteSize;
    }

    public String getSha256() {
        return sha256;
    }

    public void setSha256(String sha256) {
        this.sha256 = sha256;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public boolean isPurged() {
        return isPurged;
    }

    public void setPurged(boolean purged) {
        isPurged = purged;
    }

    public OffsetDateTime getPurgedAt() {
        return purgedAt;
    }

    public void setPurgedAt(OffsetDateTime purgedAt) {
        this.purgedAt = purgedAt;
    }

    public String getPurgeReason() {
        return purgeReason;
    }

    public void setPurgeReason(String purgeReason) {
        this.purgeReason = purgeReason;
    }

    public void setOriginalSha256(String originalSha256) {
        this.originalSha256 = originalSha256;
    }

    public void setMetadataStrippedAt(OffsetDateTime metadataStrippedAt) {
        this.metadataStrippedAt = metadataStrippedAt;
    }

    public void setImageWidth(Integer imageWidth) {
        this.imageWidth = imageWidth;
    }

    public void setImageHeight(Integer imageHeight) {
        this.imageHeight = imageHeight;
    }
}
