package edu.campusshield.controller;

import edu.campusshield.service.HealthService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping("/")
    public Map<String, Object> index() {
        return Map.of(
                "service", "CampusShield API (Spring Boot)",
                "api_base", "/api/v1",
                "auth_provider", "firebase",
                "endpoints", List.of(
                        "GET  /api/health",
                        "GET  /api/v1/health",
                        "GET  /api/v1/health/db",
                        "POST /api/v1/auth/register",
                        "GET  /api/v1/auth/me",
                        "PATCH /api/v1/auth/me",
                        "GET  /api/v1/locations",
                        "GET  /api/v1/categories",
                        "POST /api/v1/evidence",
                        "DEL  /api/v1/evidence/{upload_token}",
                        "GET  /api/v1/evidence/{evidence_id}",
                        "GET  /api/v1/evidence/config",
                        "POST /api/v1/reports",
                        "POST /api/v1/reports/emergency",
                        "GET  /api/v1/reports/mine",
                        "GET  /api/v1/reports/{public_ref}",
                        "POST /api/v1/reports/{public_ref}/evidence",
                        "GET  /api/v1/incidents",
                        "GET  /api/v1/incidents/{public_ref}",
                        "POST /api/v1/incidents/{public_ref}/dispatch",
                        "POST /api/v1/incidents/{public_ref}/dispatch/state",
                        "POST /api/v1/incidents/{public_ref}/category",
                        "POST /api/v1/incidents/{public_ref}/links/{link_id}",
                        "POST /api/v1/incidents/{public_ref}/status",
                        "POST /api/v1/incidents/{public_ref}/assign",
                        "POST /api/v1/incidents/{public_ref}/unassign",
                        "GET  /api/v1/notifications",
                        "POST /api/v1/notifications/{notification_id}/read"));
    }

    @GetMapping("/api/health")
    public Map<String, Object> apiHealth() {
        return Map.of("status", "ok", "message", "CampusShield API is running");
    }

    @GetMapping("/api/v1/health")
    public Map<String, Object> v1Health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/api/v1/health/db")
    public ResponseEntity<Map<String, Object>> dbHealth() {
        HealthService.DatabaseHealth health = healthService.databaseHealth();
        HttpStatus status = health.ready() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(ResponseSerializer.databaseHealth(health));
    }
}
