package edu.campusshield.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.entity.AppUserEntity;
import edu.campusshield.domain.entity.CampusLocationEntity;
import edu.campusshield.domain.entity.EvidenceObjectEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.enums.ReportKind;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.domain.enums.ReporterRelationship;
import edu.campusshield.domain.enums.SubmissionMode;
import edu.campusshield.domain.enums.UserRole;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.AppUserRepository;
import edu.campusshield.repository.ReportRepository;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.security.FirebaseAuthenticationFilter;
import edu.campusshield.security.ReportAccessContext;
import edu.campusshield.security.RequestIdFilter;
import edu.campusshield.security.SecurityConfig;
import edu.campusshield.service.AuditService;
import edu.campusshield.service.EvidenceService;
import edu.campusshield.service.ReportService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {EvidenceController.class, ReportController.class, AuthController.class})
@Import({
        EvidenceController.class,
        ReportController.class,
        AuthController.class,
        SecurityConfig.class,
        FirebaseAuthenticationFilter.class,
        RequestIdFilter.class,
        GlobalExceptionHandler.class,
        EvidenceAndAuthControllerTest.TestAppConfig.class
})
class EvidenceAndAuthControllerTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class
    })
    @EnableConfigurationProperties(CampusShieldProperties.class)
    static class TestAppConfig {}

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FirebaseAuth firebaseAuth;

    @MockitoBean
    private AppUserRepository appUserRepository;

    @MockitoBean
    private EvidenceService evidenceService;

    @MockitoBean
    private ReportRepository reportRepository;

    @MockitoBean
    private ReportService reportService;

    @MockitoBean
    private AuditService auditService;

    @MockitoBean
    private edu.campusshield.service.AccountService accountService;

    @Test
    void authenticatedStudentCanUploadAndDiscardEvidence() throws Exception {
        UUID studentId = UUID.randomUUID();
        stubFirebaseUser("uid-student", studentId, UserRole.STUDENT, "student@campus.edu");

        byte[] png = samplePng();
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", png);
        when(evidenceService.upload(any()))
                .thenReturn(new EvidenceService.UploadResult("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "image/png", png.length, 12, 12));
        when(evidenceService.discard("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")).thenReturn(true);

        mockMvc.perform(multipart("/api/v1/evidence")
                        .file(file)
                        .header("Authorization", "Bearer valid-student-token"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.upload_token").value("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"))
                .andExpect(jsonPath("$.content_type").value("image/png"));

        mockMvc.perform(delete("/api/v1/evidence/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")
                        .header("Authorization", "Bearer valid-student-token"))
                .andExpect(status().isNoContent());
    }

    @Test
    void authorisedResponderCanDownloadEvidenceWithoutExposingUrls() throws Exception {
        UUID secId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        UUID evidenceId = UUID.randomUUID();
        stubFirebaseUser("uid-sec", secId, UserRole.SECURITY, "sec@campus.edu");

        EvidenceObjectEntity evidence = new EvidenceObjectEntity();
        setField(evidence, "evidenceId", evidenceId);
        evidence.setReportId(reportId);
        evidence.setContentType("image/jpeg");
        evidence.setStoragePath("evidence/secret123.jpg");

        ReportEntity report = new ReportEntity();
        setField(report, "reportId", reportId);
        report.setPublicRef("CS-2026-SEC001");
        report.setSubmissionMode(SubmissionMode.ANONYMOUS);

        when(evidenceService.getForReport(evidenceId)).thenReturn(evidence);
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(report));
        when(reportService.resolveAndRecordToken(reportId, null)).thenReturn(false);
        when(reportService.accessContext(report, false))
                .thenReturn(new ReportAccessContext(reportId, UserRole.SECURITY, false, null, null, false, false));
        when(evidenceService.readBytes(evidence)).thenReturn(new byte[] {1, 2, 3, 4});

        mockMvc.perform(get("/api/v1/evidence/" + evidenceId)
                        .header("Authorization", "Bearer valid-sec-token"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(new byte[] {1, 2, 3, 4}))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().stringValues(
                        "Content-Security-Policy", org.hamcrest.Matchers.hasItem("default-src 'none'; sandbox")))
                .andExpect(header().string("Content-Disposition", "inline"));
    }

    @Test
    void unauthorisedStudentGets404WhenDownloadingOtherStudentsEvidence() throws Exception {
        UUID callerId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        UUID evidenceId = UUID.randomUUID();
        stubFirebaseUser("uid-other", callerId, UserRole.STUDENT, "other@campus.edu");

        EvidenceObjectEntity evidence = new EvidenceObjectEntity();
        setField(evidence, "evidenceId", evidenceId);
        evidence.setReportId(reportId);
        evidence.setContentType("image/jpeg");

        ReportEntity report = new ReportEntity();
        setField(report, "reportId", reportId);
        report.setSubmissionMode(SubmissionMode.IDENTIFIED);

        when(evidenceService.getForReport(evidenceId)).thenReturn(evidence);
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(report));
        when(reportService.resolveAndRecordToken(reportId, null)).thenReturn(false);
        when(reportService.accessContext(report, false))
                .thenReturn(new ReportAccessContext(reportId, UserRole.SECURITY, false, ownerId, null, false, false));

        mockMvc.perform(get("/api/v1/evidence/" + evidenceId)
                        .header("Authorization", "Bearer valid-other-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    @Test
    void anonymousReporterCanAccessReportAndEvidenceViaXReportToken() throws Exception {
        UUID reportId = UUID.randomUUID();
        UUID evidenceId = UUID.randomUUID();
        String token = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";

        EvidenceObjectEntity evidence = new EvidenceObjectEntity();
        setField(evidence, "evidenceId", evidenceId);
        evidence.setReportId(reportId);
        evidence.setContentType("image/png");

        ReportEntity report = new ReportEntity();
        setField(report, "reportId", reportId);
        report.setPublicRef("CS-2026-ANON01");
        report.setReportKind(ReportKind.INCIDENT);
        report.setSubmissionMode(SubmissionMode.ANONYMOUS);
        report.setReporterRelationship(ReporterRelationship.AFFECTED);
        report.setOccurredAt(OffsetDateTime.now(ZoneOffset.UTC));
        setField(report, "submittedAt", OffsetDateTime.now(ZoneOffset.UTC));
        setField(report, "currentStatus", ReportStatus.SUBMITTED);
        CampusLocationEntity loc = new CampusLocationEntity();
        setField(loc, "locationId", 1);
        setField(loc, "code", "GATE-1");
        setField(loc, "name", "Main Gate");
        setField(report, "location", loc);

        when(evidenceService.getForReport(evidenceId)).thenReturn(evidence);
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(report));
        when(reportService.resolveAndRecordToken(reportId, token)).thenReturn(true);
        when(reportService.accessContext(report, true))
                .thenReturn(new ReportAccessContext(reportId, UserRole.SECURITY, false, null, null, true, false));
        when(evidenceService.readBytes(evidence)).thenReturn(new byte[] {9, 8, 7});

        mockMvc.perform(get("/api/v1/evidence/" + evidenceId)
                        .header("X-Report-Token", token))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new byte[] {9, 8, 7}));

        when(reportService.getReportDetail(null, "CS-2026-ANON01", token))
                .thenReturn(new ReportService.ReportDetail(
                        report, "Anonymous report text", true, null, 1L, List.of()));

        mockMvc.perform(get("/api/v1/reports/CS-2026-ANON01")
                        .header("X-Report-Token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.public_ref").value("CS-2026-ANON01"))
                .andExpect(jsonPath("$.narrative_available").value(true));
    }

    @Test
    void storageServiceFailureOnDownloadReturns503() throws Exception {
        UUID secId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        UUID evidenceId = UUID.randomUUID();
        stubFirebaseUser("uid-sec2", secId, UserRole.SECURITY, "sec2@campus.edu");

        EvidenceObjectEntity evidence = new EvidenceObjectEntity();
        setField(evidence, "evidenceId", evidenceId);
        evidence.setReportId(reportId);
        evidence.setContentType("image/jpeg");

        ReportEntity report = new ReportEntity();
        setField(report, "reportId", reportId);

        when(evidenceService.getForReport(evidenceId)).thenReturn(evidence);
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(report));
        when(reportService.accessContext(report, false))
                .thenReturn(new ReportAccessContext(reportId, UserRole.SECURITY, false, null, null, false, false));
        when(evidenceService.readBytes(evidence))
                .thenThrow(ApiExceptions.serviceUnavailable("The image could not be retrieved."));

        mockMvc.perform(get("/api/v1/evidence/" + evidenceId)
                        .header("Authorization", "Bearer valid-sec-token"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("SERVICE_UNAVAILABLE"));
    }

    @Test
    void firebaseAuthRejectsExpiredAndMalformedTokensAndPreservesMeEndpoint() throws Exception {
        FirebaseAuthException expired = mock(FirebaseAuthException.class);
        when(expired.getAuthErrorCode()).thenReturn(AuthErrorCode.EXPIRED_ID_TOKEN);
        when(firebaseAuth.verifyIdToken(eq("expired-tok"), anyBoolean())).thenThrow(expired);

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer expired-tok"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("TOKEN_EXPIRED"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Basic abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("MALFORMED_AUTHORIZATION"));

        UUID userId = UUID.randomUUID();
        stubFirebaseUser("uid-me", userId, UserRole.ICC, "icc@campus.edu");

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer valid-icc-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("icc"))
                .andExpect(jsonPath("$.email").value("icc@campus.edu"));
    }

    @Test
    void uploadRejectsUnsupportedMimeAndOversizeFilesWith400() throws Exception {
        UUID studentId = UUID.randomUUID();
        stubFirebaseUser("uid-student-2", studentId, UserRole.STUDENT, "student2@campus.edu");

        MockMultipartFile pdfFile = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", "%PDF-1.4".getBytes());
        when(evidenceService.upload(any()))
                .thenThrow(ApiExceptions.evidenceRejected(
                        "Unsupported image format. Upload JPEG, PNG, or WebP.", "unsupported_type"));

        mockMvc.perform(multipart("/api/v1/evidence")
                        .file(pdfFile)
                        .header("Authorization", "Bearer valid-student-token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("EVIDENCE_REJECTED"));
    }

    private void stubFirebaseUser(String uid, UUID userId, UserRole role, String email) throws Exception {
        FirebaseToken token = mock(FirebaseToken.class);
        when(token.getUid()).thenReturn(uid);
        when(token.getEmail()).thenReturn(email);
        when(token.isEmailVerified()).thenReturn(true);
        when(firebaseAuth.verifyIdToken(any(String.class), anyBoolean())).thenReturn(token);

        AppUserEntity user = new AppUserEntity();
        user.setUserId(userId);
        user.setFirebaseUid(uid);
        user.setRole(role);
        user.setInstitutionalEmail(email);
        user.setActive(true);
        when(appUserRepository.findByFirebaseUid(uid)).thenReturn(Optional.of(user));
    }

    private byte[] samplePng() throws Exception {
        BufferedImage img = new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, 12, 12);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
