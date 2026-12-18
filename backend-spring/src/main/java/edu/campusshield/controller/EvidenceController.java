package edu.campusshield.controller;

import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.entity.EvidenceObjectEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.ReportRepository;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.security.AuthorizationPolicy;
import edu.campusshield.security.ReportAccessContext;
import edu.campusshield.security.RequestIdFilter;
import edu.campusshield.service.AuditService;
import edu.campusshield.service.EvidenceService;
import edu.campusshield.service.ReportService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/evidence")
public class EvidenceController {

    private final EvidenceService evidenceService;
    private final ReportRepository reportRepository;
    private final ReportService reportService;
    private final AuditService auditService;
    private final CampusShieldProperties properties;

    public EvidenceController(
            EvidenceService evidenceService,
            ReportRepository reportRepository,
            ReportService reportService,
            AuditService auditService,
            CampusShieldProperties properties) {
        this.evidenceService = evidenceService;
        this.reportRepository = reportRepository;
        this.reportService = reportService;
        this.auditService = auditService;
        this.properties = properties;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadEvidence(
            Authentication authentication,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) throws IOException {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        byte[] data = file.getBytes();
        if (data.length == 0) {
            throw ApiExceptions.validationField("The file is empty.", "file", "No data received.");
        }

        EvidenceService.UploadResult result = evidenceService.upload(data);

        auditService.recordSuccess(
                "evidence.upload",
                "pending",
                "pending",
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                Map.of("content_type", result.contentType(), "byte_size", result.byteSize()));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("upload_token", result.uploadToken());
        body.put("content_type", result.contentType());
        body.put("byte_size", result.byteSize());
        body.put("width", result.width());
        body.put("height", result.height());
        body.put("notice",
                "Hidden location and device data have been removed from this image. "
                        + "Anything visible in the picture itself is unchanged.");
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @DeleteMapping("/{upload_token}")
    public ResponseEntity<Void> discardEvidence(
            Authentication authentication,
            @PathVariable("upload_token") String uploadToken,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        boolean removed = evidenceService.discard(uploadToken);
        if (!removed) {
            throw ApiExceptions.notFound("No such pending upload.");
        }
        auditService.recordSuccess(
                "evidence.discard",
                "pending",
                "pending",
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                null);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of(
                "max_bytes", properties.getMaxImageUploadBytes(),
                "accepted_types", List.of("image/jpeg", "image/png", "image/webp"),
                "max_per_report", properties.getMaxEvidencePerReport());
    }

    @GetMapping("/{evidence_id}")
    public ResponseEntity<byte[]> getEvidence(
            Authentication authentication,
            @PathVariable("evidence_id") String evidenceIdRaw,
            @RequestHeader(name = "X-Report-Token", required = false) String reportToken,
            HttpServletRequest request) {
        UUID evidenceId;
        try {
            evidenceId = UUID.fromString(evidenceIdRaw);
        } catch (IllegalArgumentException ex) {
            throw ApiExceptions.notFound("No such evidence.");
        }

        EvidenceObjectEntity evidence = evidenceService.getForReport(evidenceId);
        ReportEntity report = reportRepository.findById(evidence.getReportId())
                .orElseThrow(() -> ApiExceptions.notFound("No such evidence."));

        boolean viaToken = reportService.resolveAndRecordToken(report.getReportId(), reportToken);
        AppPrincipal principal = AuthController.optionalAppPrincipal(authentication);
        ReportAccessContext ctx = reportService.accessContext(report, viaToken);

        if (!AuthorizationPolicy.canViewReport(principal, ctx)) {
            auditService.recordDenied(
                    "evidence.view",
                    "evidence",
                    evidenceId.toString(),
                    principal,
                    RequestIdFilter.currentRequestId(request),
                    null);
            throw ApiExceptions.notFound("No such evidence.");
        }

        byte[] bytes = evidenceService.readBytes(evidence);

        auditService.recordSuccess(
                "evidence.view",
                "evidence",
                evidenceId.toString(),
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                Map.of("via_token", viaToken, "content_type", evidence.getContentType()));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(evidence.getContentType()));
        headers.setContentLength(bytes.length);
        headers.setCacheControl("private, no-store, max-age=0");
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline");
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Content-Security-Policy", "default-src 'none'; sandbox");

        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
