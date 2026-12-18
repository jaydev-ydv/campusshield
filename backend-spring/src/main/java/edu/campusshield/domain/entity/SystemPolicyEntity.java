package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.PgEnumTypes.PolicyOriginType;
import edu.campusshield.domain.enums.PolicyOrigin;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "system_policy", schema = "core")
public class SystemPolicyEntity {

    @Id
    @Column(name = "policy_key", nullable = false)
    private String policyKey;

    @Column(name = "policy_value", nullable = false)
    private String policyValue;

    @Column(name = "value_type", nullable = false)
    private String valueType;

    @Type(PolicyOriginType.class)
    @Column(name = "origin", nullable = false)
    private PolicyOrigin origin;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "min_value")
    private String minValue;

    @Column(name = "max_value")
    private String maxValue;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime updatedAt;

    public String getPolicyKey() {
        return policyKey;
    }

    public String getPolicyValue() {
        return policyValue;
    }
}
