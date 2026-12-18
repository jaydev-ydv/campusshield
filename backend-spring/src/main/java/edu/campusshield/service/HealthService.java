package edu.campusshield.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HealthService {

    private static final Logger log = LoggerFactory.getLogger(HealthService.class);
    private static final List<String> EXPECTED_SCHEMAS = List.of(
            "identity", "core", "evidence", "ml", "analytics", "intervention", "notify", "audit");

    @PersistenceContext
    private EntityManager entityManager;

    public record DatabaseHealth(
            boolean connected,
            boolean ready,
            String serverVersion,
            String migrationRevision,
            List<String> schemasPresent,
            List<String> schemasMissing,
            String error) {}

    @Transactional(readOnly = true)
    public DatabaseHealth databaseHealth() {
        try {
            Object ping = entityManager.createNativeQuery("SELECT 1").getSingleResult();
            boolean connected = ping != null;

            String serverVersion = String.valueOf(
                    entityManager.createNativeQuery("SHOW server_version").getSingleResult());

            @SuppressWarnings("unchecked")
            List<String> present = entityManager.createNativeQuery(
                    "SELECT schema_name FROM information_schema.schemata "
                            + "WHERE schema_name IN (:names) ORDER BY schema_name")
                    .setParameter("names", EXPECTED_SCHEMAS)
                    .getResultList();

            List<String> missing = new ArrayList<>();
            for (String expected : EXPECTED_SCHEMAS) {
                if (!present.contains(expected)) {
                    missing.add(expected);
                }
            }

            String revision = null;
            try {
                Object rev = entityManager.createNativeQuery(
                        "SELECT version_num FROM public.alembic_version").getSingleResult();
                revision = rev != null ? rev.toString() : null;
            } catch (Exception ignored) {
                revision = null;
            }

            boolean ready = connected && missing.isEmpty();
            return new DatabaseHealth(connected, ready, serverVersion, revision, present, missing, null);
        } catch (Exception ex) {
            log.warn("Database health check failed: {}", ex.getMessage());
            return new DatabaseHealth(
                    false, false, null, null, List.of(), EXPECTED_SCHEMAS, ex.getClass().getSimpleName());
        }
    }
}
