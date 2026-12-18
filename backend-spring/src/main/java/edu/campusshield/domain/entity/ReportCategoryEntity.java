package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.PgEnumTypes.ReportKindType;
import edu.campusshield.domain.enums.PgEnumTypes.UserRoleType;
import edu.campusshield.domain.enums.ReportKind;
import edu.campusshield.domain.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "report_category", schema = "core")
public class ReportCategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "category_id", nullable = false, updatable = false)
    private Short categoryId;

    @Column(name = "code", nullable = false)
    private String code;

    @Column(name = "label", nullable = false)
    private String label;

    @Type(ReportKindType.class)
    @Column(name = "kind", nullable = false)
    private ReportKind kind;

    @Type(UserRoleType.class)
    @Column(name = "routes_to_role", nullable = false)
    private UserRole routesToRole;

    @Column(name = "base_severity", nullable = false)
    private short baseSeverity;

    @Column(name = "requires_confidentiality", nullable = false)
    private boolean requiresConfidentiality;

    @Column(name = "emergency_eligible", nullable = false)
    private boolean emergencyEligible;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    public Short getCategoryId() {
        return categoryId;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public ReportKind getKind() {
        return kind;
    }

    public UserRole getRoutesToRole() {
        return routesToRole;
    }

    public short getBaseSeverity() {
        return baseSeverity;
    }

    public boolean isRequiresConfidentiality() {
        return requiresConfidentiality;
    }

    public boolean isEmergencyEligible() {
        return emergencyEligible;
    }

    public boolean isActive() {
        return isActive;
    }
}
