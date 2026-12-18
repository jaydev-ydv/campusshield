package edu.campusshield.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "campusshield")
public class CampusShieldProperties {

    private String campusTimezone = "Asia/Kolkata";
    private List<String> corsAllowedOrigins = List.of("http://localhost:5173", "http://127.0.0.1:5173");
    private String auditIpPepper = "";
    private int maxEvidencePerReport = 5;
    private long maxImageUploadBytes = 5L * 1024 * 1024;
    private int pendingUploadTtlHours = 6;
    private int anonymousTokenTtlDays = 180;
    private final Firebase firebase = new Firebase();
    private final Storage storage = new Storage();
    private final Supabase supabase = new Supabase();

    public static class Firebase {
        private String projectId = "";
        private String credentialsPath = "";
        private String credentialsJson = "";
        private boolean checkRevoked = false;
        private String storageBucket = "";

        public String getProjectId() {
            return projectId;
        }

        public void setProjectId(String projectId) {
            this.projectId = projectId;
        }

        public String getCredentialsPath() {
            return credentialsPath;
        }

        public void setCredentialsPath(String credentialsPath) {
            this.credentialsPath = credentialsPath;
        }

        public String getCredentialsJson() {
            return credentialsJson;
        }

        public void setCredentialsJson(String credentialsJson) {
            this.credentialsJson = credentialsJson;
        }

        public boolean isCheckRevoked() {
            return checkRevoked;
        }

        public void setCheckRevoked(boolean checkRevoked) {
            this.checkRevoked = checkRevoked;
        }

        public String getStorageBucket() {
            return storageBucket;
        }

        public void setStorageBucket(String storageBucket) {
            this.storageBucket = storageBucket;
        }
    }

    public static class Storage {
        private String provider = "supabase";

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }
    }

    public static class Supabase {
        private String url = "";
        private String secretKey = "";
        private String bucket = "campusshield-evidence";
        private int connectTimeoutMs = 10_000;
        private int readTimeoutMs = 30_000;

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getSecretKey() {
            return secretKey;
        }

        public void setSecretKey(String secretKey) {
            this.secretKey = secretKey;
        }

        public String getBucket() {
            return bucket;
        }

        public void setBucket(String bucket) {
            this.bucket = bucket;
        }

        public int getConnectTimeoutMs() {
            return connectTimeoutMs;
        }

        public void setConnectTimeoutMs(int connectTimeoutMs) {
            this.connectTimeoutMs = connectTimeoutMs;
        }

        public int getReadTimeoutMs() {
            return readTimeoutMs;
        }

        public void setReadTimeoutMs(int readTimeoutMs) {
            this.readTimeoutMs = readTimeoutMs;
        }
    }

    public String getCampusTimezone() {
        return campusTimezone;
    }

    public void setCampusTimezone(String campusTimezone) {
        this.campusTimezone = campusTimezone;
    }

    public List<String> getCorsAllowedOrigins() {
        return corsAllowedOrigins;
    }

    public void setCorsAllowedOrigins(List<String> corsAllowedOrigins) {
        this.corsAllowedOrigins = corsAllowedOrigins;
    }

    public String getAuditIpPepper() {
        return auditIpPepper;
    }

    public void setAuditIpPepper(String auditIpPepper) {
        this.auditIpPepper = auditIpPepper;
    }

    public int getMaxEvidencePerReport() {
        return maxEvidencePerReport;
    }

    public void setMaxEvidencePerReport(int maxEvidencePerReport) {
        this.maxEvidencePerReport = maxEvidencePerReport;
    }

    public long getMaxImageUploadBytes() {
        return maxImageUploadBytes;
    }

    public void setMaxImageUploadBytes(long maxImageUploadBytes) {
        this.maxImageUploadBytes = maxImageUploadBytes;
    }

    public int getPendingUploadTtlHours() {
        return pendingUploadTtlHours;
    }

    public void setPendingUploadTtlHours(int pendingUploadTtlHours) {
        this.pendingUploadTtlHours = pendingUploadTtlHours;
    }

    public int getAnonymousTokenTtlDays() {
        return anonymousTokenTtlDays;
    }

    public void setAnonymousTokenTtlDays(int anonymousTokenTtlDays) {
        this.anonymousTokenTtlDays = anonymousTokenTtlDays;
    }

    public Firebase getFirebase() {
        return firebase;
    }

    public Storage getStorage() {
        return storage;
    }

    public Supabase getSupabase() {
        return supabase;
    }
}
