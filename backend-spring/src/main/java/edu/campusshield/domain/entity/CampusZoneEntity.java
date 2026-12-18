package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.PgEnumTypes.UserRoleType;
import edu.campusshield.domain.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "campus_zone", schema = "core")
public class CampusZoneEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "zone_id", nullable = false, updatable = false)
    private Integer zoneId;

    @Column(name = "code", nullable = false)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Type(UserRoleType.class)
    @Column(name = "responsible_role")
    private UserRole responsibleRole;

    public Integer getZoneId() {
        return zoneId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public UserRole getResponsibleRole() {
        return responsibleRole;
    }
}
