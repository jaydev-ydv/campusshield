package edu.campusshield.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.entity.EvidenceObjectEntity;
import edu.campusshield.domain.entity.PendingUploadEntity;
import edu.campusshield.domain.enums.StorageBackend;
import edu.campusshield.exception.ApiException;
import edu.campusshield.repository.EvidenceObjectRepository;
import edu.campusshield.repository.PendingUploadRepository;
import edu.campusshield.storage.StorageProvider;
import edu.campusshield.util.CryptoAndTimeUtils;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Optional;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class EvidenceServiceTest {

    @Mock
    private PendingUploadRepository pendingUploadRepository;

    @Mock
    private EvidenceObjectRepository evidenceObjectRepository;

    @Mock
    private StorageProvider storageProvider;

    private EvidenceService evidenceService;

    @BeforeEach
    void setUp() {
        CampusShieldProperties props = new CampusShieldProperties();
        props.setMaxImageUploadBytes(5L * 1024 * 1024);
        props.setPendingUploadTtlHours(6);
        evidenceService = new EvidenceService(
                pendingUploadRepository, evidenceObjectRepository, storageProvider, props);
    }

    @Test
    void uploadStoresSanitisedBytesAndStagesPendingMetadata() throws Exception {
        when(storageProvider.backend()).thenReturn(StorageBackend.LOCAL);
        when(pendingUploadRepository.saveAndFlush(any(PendingUploadEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        EvidenceService.UploadResult result = evidenceService.upload(samplePng());

        assertThat(result.uploadToken()).matches("^[a-f0-9]{32}$");
        assertThat(result.contentType()).isEqualTo("image/png");
        assertThat(result.width()).isEqualTo(16);
        assertThat(result.height()).isEqualTo(16);

        ArgumentCaptor<String> pathCaptor = ArgumentCaptor.forClass(String.class);
        verify(storageProvider).put(pathCaptor.capture(), any(byte[].class), eq("image/png"));
        assertThat(pathCaptor.getValue()).matches("^evidence/[a-f0-9]{32}\\.png$");
    }

    @Test
    void uploadDeletesStorageObjectIfDatabaseSaveFails() throws Exception {
        when(storageProvider.backend()).thenReturn(StorageBackend.LOCAL);
        when(pendingUploadRepository.saveAndFlush(any(PendingUploadEntity.class)))
                .thenThrow(new RuntimeException("DB connection lost"));

        assertThatThrownBy(() -> evidenceService.upload(samplePng()))
                .isInstanceOf(RuntimeException.class);

        verify(storageProvider).delete(anyString());
    }

    @Test
    void discardDeletesStorageBeforeDatabaseRowAndKeepsDbRowIfStorageFails() {
        String token = "0123456789abcdef0123456789abcdef";
        PendingUploadEntity pending = new PendingUploadEntity();
        pending.setTokenHash(CryptoAndTimeUtils.sha256Hex(token));
        pending.setStoragePath("evidence/abc.png");

        when(pendingUploadRepository.findByTokenHash(pending.getTokenHash()))
                .thenReturn(Optional.of(pending));
        doThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "Supabase down"))
                .when(storageProvider).delete("evidence/abc.png");

        assertThatThrownBy(() -> evidenceService.discard(token))
                .isInstanceOf(ApiException.class);

        verify(pendingUploadRepository, never()).delete(any());
    }

    @Test
    void purgeAttachedEvidenceDeletesStorageThenMarksPurged() {
        UUID evidenceId = UUID.randomUUID();
        EvidenceObjectEntity entity = new EvidenceObjectEntity();
        entity.setStoragePath("evidence/attached123.jpg");
        entity.setPurged(false);

        when(evidenceObjectRepository.findByEvidenceIdAndIsPurgedFalse(evidenceId))
                .thenReturn(Optional.of(entity));
        when(storageProvider.delete("evidence/attached123.jpg")).thenReturn(true);

        evidenceService.purgeAttachedEvidence(evidenceId, "admin_request");

        verify(storageProvider).delete("evidence/attached123.jpg");
        assertThat(entity.isPurged()).isTrue();
        assertThat(entity.getPurgeReason()).isEqualTo("admin_request");
        assertThat(entity.getPurgedAt()).isNotNull();
        verify(evidenceObjectRepository).saveAndFlush(entity);
    }

    private byte[] samplePng() throws Exception {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 16, 16);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
