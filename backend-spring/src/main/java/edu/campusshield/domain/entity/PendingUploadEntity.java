package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.PgEnumTypes.StorageBackendType;
import edu.campusshield.domain.enums.StorageBackend;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "pending_upload", schema = "evidence")
public class PendingUploadEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "upload_id", nullable = false, updatable = false)
    private UUID uploadId;

    @Column(name = "token_hash", nullable = false)
    private String tokenHash;

    @Type(StorageBackendType.class)
    @Column(name = "storage_backend", nullable = false)
    private StorageBackend storageBackend;

    @Column(name = "storage_path", nullable = false)
    private String storagePath;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "byte_size", nullable = false)
    private long byteSize;

    @Column(name = "sha256", nullable = false)
    private String sha256;

    @Column(name = "original_sha256", nullable = false)
    private String originalSha256;

    @Column(name = "exif_latitude", precision = 9, scale = 6)
    private BigDecimal exifLatitude;

    @Column(name = "exif_longitude", precision = 9, scale = 6)
    private BigDecimal exifLongitude;

    @Column(name = "exif_captured_at")
    private OffsetDateTime exifCapturedAt;

    @Column(name = "image_width", nullable = false)
    private int imageWidth;

    @Column(name = "image_height", nullable = false)
    private int imageHeight;

    @Column(name = "metadata_stripped_at", nullable = false)
    private OffsetDateTime metadataStrippedAt;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    public UUID getUploadId() {
        return uploadId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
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

    public String getOriginalSha256() {
        return originalSha256;
    }

    public void setOriginalSha256(String originalSha256) {
        this.originalSha256 = originalSha256;
    }

    public BigDecimal getExifLatitude() {
        return exifLatitude;
    }

    public void setExifLatitude(BigDecimal exifLatitude) {
        this.exifLatitude = exifLatitude;
    }

    public BigDecimal getExifLongitude() {
        return exifLongitude;
    }

    public void setExifLongitude(BigDecimal exifLongitude) {
        this.exifLongitude = exifLongitude;
    }

    public OffsetDateTime getExifCapturedAt() {
        return exifCapturedAt;
    }

    public void setExifCapturedAt(OffsetDateTime exifCapturedAt) {
        this.exifCapturedAt = exifCapturedAt;
    }

    public int getImageWidth() {
        return imageWidth;
    }

    public void setImageWidth(int imageWidth) {
        this.imageWidth = imageWidth;
    }

    public int getImageHeight() {
        return imageHeight;
    }

    public void setImageHeight(int imageHeight) {
        this.imageHeight = imageHeight;
    }

    public OffsetDateTime getMetadataStrippedAt() {
        return metadataStrippedAt;
    }

    public void setMetadataStrippedAt(OffsetDateTime metadataStrippedAt) {
        this.metadataStrippedAt = metadataStrippedAt;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(OffsetDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }
}
