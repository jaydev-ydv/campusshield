package edu.campusshield.service;

import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.entity.EvidenceObjectEntity;
import edu.campusshield.domain.entity.PendingUploadEntity;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.EvidenceObjectRepository;
import edu.campusshield.repository.PendingUploadRepository;
import edu.campusshield.storage.StorageProvider;
import edu.campusshield.util.CryptoAndTimeUtils;
import edu.campusshield.util.ExifLocationExtractor;
import edu.campusshield.util.ImageSanitizer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvidenceService {

    private static final Logger log = LoggerFactory.getLogger(EvidenceService.class);

    private final PendingUploadRepository pendingUploadRepository;
    private final EvidenceObjectRepository evidenceObjectRepository;
    private final StorageProvider storageProvider;
    private final CampusShieldProperties properties;

    public EvidenceService(
            PendingUploadRepository pendingUploadRepository,
            EvidenceObjectRepository evidenceObjectRepository,
            StorageProvider storageProvider,
            CampusShieldProperties properties) {
        this.pendingUploadRepository = pendingUploadRepository;
        this.evidenceObjectRepository = evidenceObjectRepository;
        this.storageProvider = storageProvider;
        this.properties = properties;
    }

    public record UploadResult(
            String uploadToken,
            String contentType,
            long byteSize,
            int width,
            int height) {}

    @Transactional
    public UploadResult upload(byte[] rawBytes) {
        ImageSanitizer.SanitisedImage sanitised = ImageSanitizer.sanitise(
                rawBytes, properties.getMaxImageUploadBytes());

        // Extract EXIF GPS from original bytes BEFORE they are discarded
        ExifLocationExtractor.PhotoLocation photoLocation = ExifLocationExtractor.extract(rawBytes);

        String ext = switch (sanitised.contentType()) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> throw ApiExceptions.evidenceRejected(
                    "That file is not a JPEG, PNG or WebP image.", "unsupported_format");
        };
        String storagePath = "evidence/" + UUID.randomUUID().toString().replace("-", "") + "." + ext;

        storageProvider.put(storagePath, sanitised.data(), sanitised.contentType());

        String rawToken = CryptoAndTimeUtils.generateTokenHex16();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        try {
            PendingUploadEntity pending = new PendingUploadEntity();
            pending.setTokenHash(CryptoAndTimeUtils.sha256Hex(rawToken));
            pending.setStorageBackend(storageProvider.backend());
            pending.setStoragePath(storagePath);
            pending.setContentType(sanitised.contentType());
            pending.setByteSize(sanitised.data().length);
            pending.setSha256(sanitised.sha256());
            pending.setOriginalSha256(sanitised.originalSha256());
            pending.setImageWidth(sanitised.width());
            pending.setImageHeight(sanitised.height());
            pending.setMetadataStrippedAt(now);
            pending.setExpiresAt(now.plusHours(properties.getPendingUploadTtlHours()));
            if (photoLocation != null) {
                pending.setExifLatitude(BigDecimal.valueOf(photoLocation.latitude()).setScale(6, RoundingMode.HALF_UP));
                pending.setExifLongitude(BigDecimal.valueOf(photoLocation.longitude()).setScale(6, RoundingMode.HALF_UP));
                pending.setExifCapturedAt(photoLocation.capturedAt());
            }
            pendingUploadRepository.saveAndFlush(pending);
        } catch (RuntimeException ex) {
            try {
                storageProvider.delete(storagePath);
            } catch (RuntimeException cleanupEx) {
                log.warn("Failed to clean up staged storage object after DB failure: {}",
                        cleanupEx.getClass().getSimpleName());
            }
            throw ex;
        }

        return new UploadResult(
                rawToken,
                sanitised.contentType(),
                sanitised.data().length,
                sanitised.width(),
                sanitised.height());
    }

    @Transactional
    public boolean discard(String rawToken) {
        PendingUploadEntity pending = pendingUploadRepository
                .findByTokenHash(CryptoAndTimeUtils.sha256Hex(rawToken))
                .orElse(null);
        if (pending == null) {
            return false;
        }
        storageProvider.delete(pending.getStoragePath());
        pendingUploadRepository.delete(pending);
        return true;
    }

    public record AttachResult(
            List<EvidenceObjectEntity> attached,
            LocationResolverService.LocationSignal firstPhotoSignal) {}

    @Transactional
    public List<EvidenceObjectEntity> attachAll(List<String> tokens, UUID reportId, int limit) {
        return attachAllWithSignal(tokens, reportId, limit).attached();
    }

    @Transactional
    public AttachResult attachAllWithSignal(List<String> tokens, UUID reportId, int limit) {
        if (tokens == null || tokens.isEmpty()) {
            return new AttachResult(List.of(), null);
        }
        if (tokens.size() > limit) {
            throw ApiExceptions.validationField(
                    "At most " + limit + " images per report.",
                    "evidence_tokens",
                    "Too many images.");
        }
        if (new HashSet<>(tokens).size() != tokens.size()) {
            throw ApiExceptions.validationField(
                    "The same image was attached twice.",
                    "evidence_tokens",
                    "Duplicate token.");
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<EvidenceObjectEntity> attached = new ArrayList<>();
        LocationResolverService.LocationSignal signal = null;

        for (String token : tokens) {
            PendingUploadEntity pending = pendingUploadRepository
                    .findByTokenHash(CryptoAndTimeUtils.sha256Hex(token))
                    .orElse(null);
            if (pending == null || !pending.getExpiresAt().isAfter(now)) {
                throw ApiExceptions.validationField(
                        "One of the attached images is no longer available. Please add it again.",
                        "evidence_tokens",
                        "Unknown or expired image.");
            }
            if (signal == null
                    && pending.getExifLatitude() != null
                    && pending.getExifLongitude() != null) {
                signal = new LocationResolverService.LocationSignal(
                        pending.getExifLatitude().doubleValue(),
                        pending.getExifLongitude().doubleValue(),
                        edu.campusshield.domain.enums.LocationSignalSource.PHOTO_EXIF,
                        pending.getExifCapturedAt(),
                        null);
            }
            EvidenceObjectEntity obj = new EvidenceObjectEntity();
            obj.setReportId(reportId);
            obj.setStorageBackend(pending.getStorageBackend());
            obj.setStoragePath(pending.getStoragePath());
            obj.setContentType(pending.getContentType());
            obj.setByteSize(pending.getByteSize());
            obj.setSha256(pending.getSha256());
            obj.setOriginalFilename(null);
            obj.setOriginalSha256(pending.getOriginalSha256());
            obj.setMetadataStrippedAt(pending.getMetadataStrippedAt());
            obj.setImageWidth(pending.getImageWidth());
            obj.setImageHeight(pending.getImageHeight());
            attached.add(evidenceObjectRepository.saveAndFlush(obj));
            pendingUploadRepository.delete(pending);
        }
        return new AttachResult(attached, signal);
    }

    @Transactional(readOnly = true)
    public EvidenceObjectEntity getForReport(UUID evidenceId) {
        return evidenceObjectRepository.findByEvidenceIdAndIsPurgedFalse(evidenceId)
                .orElseThrow(() -> ApiExceptions.notFound("No such evidence."));
    }

    public byte[] readBytes(EvidenceObjectEntity evidence) {
        return storageProvider.get(evidence.getStoragePath());
    }

    @Transactional
    public void purgeAttachedEvidence(UUID evidenceId, String reason) {
        EvidenceObjectEntity evidence = getForReport(evidenceId);
        // Delete storage object first so a storage failure preserves the DB record for retry.
        storageProvider.delete(evidence.getStoragePath());
        evidence.setPurged(true);
        evidence.setPurgedAt(OffsetDateTime.now(ZoneOffset.UTC));
        evidence.setPurgeReason(reason);
        evidenceObjectRepository.saveAndFlush(evidence);
    }
}
