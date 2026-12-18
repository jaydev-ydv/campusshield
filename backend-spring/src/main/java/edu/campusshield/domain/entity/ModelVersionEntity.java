package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.MlTask;
import edu.campusshield.domain.enums.ModelFamily;
import edu.campusshield.domain.enums.PgEnumTypes.MlTaskType;
import edu.campusshield.domain.enums.PgEnumTypes.ModelFamilyType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Type;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "model_version", schema = "ml")
public class ModelVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "model_id", nullable = false, updatable = false)
    private UUID modelId;

    @Column(name = "name", nullable = false)
    private String name;

    @Type(MlTaskType.class)
    @Column(name = "task", nullable = false)
    private MlTask task;

    @Type(ModelFamilyType.class)
    @Column(name = "family", nullable = false)
    private ModelFamily family;

    @Column(name = "version", nullable = false)
    private String version;

    @Column(name = "artifact_uri")
    private String artifactUri;

    @Column(name = "embedding_dim")
    private Short embeddingDim;

    @Column(name = "trained_at")
    private OffsetDateTime trainedAt;

    @Column(name = "training_rows")
    private Integer trainingRows;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "hyperparameters", columnDefinition = "jsonb")
    private Map<String, Object> hyperparameters;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "headline_metrics", columnDefinition = "jsonb")
    private Map<String, Object> headlineMetrics;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = false;

    public UUID getModelId() {
        return modelId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public MlTask getTask() {
        return task;
    }

    public void setTask(MlTask task) {
        this.task = task;
    }

    public ModelFamily getFamily() {
        return family;
    }

    public void setFamily(ModelFamily family) {
        this.family = family;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public Map<String, Object> getHeadlineMetrics() {
        return headlineMetrics;
    }

    public void setHeadlineMetrics(Map<String, Object> headlineMetrics) {
        this.headlineMetrics = headlineMetrics;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    @SuppressWarnings("unchecked")
    public boolean isRealWorldTrained() {
        if (headlineMetrics == null) {
            return false;
        }
        Object prov = headlineMetrics.get("data_provenance");
        if (prov instanceof Map<?, ?> map) {
            Object val = map.get("is_real_world_data");
            return Boolean.TRUE.equals(val);
        }
        return false;
    }
}
