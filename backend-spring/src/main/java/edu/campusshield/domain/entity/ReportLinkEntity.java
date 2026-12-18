package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.LinkReview;
import edu.campusshield.domain.enums.LinkType;
import edu.campusshield.domain.enums.PgEnumTypes.LinkReviewType;
import edu.campusshield.domain.enums.PgEnumTypes.LinkTypeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "report_link", schema = "core")
public class ReportLinkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "link_id", nullable = false, updatable = false)
    private Long linkId;

    @Column(name = "report_id_a", nullable = false)
    private UUID reportIdA;

    @Column(name = "report_id_b", nullable = false)
    private UUID reportIdB;

    @Type(LinkTypeType.class)
    @Column(name = "link_type", nullable = false)
    private LinkType linkType;

    @Column(name = "similarity", precision = 5, scale = 4)
    private BigDecimal similarity;

    @Column(name = "method")
    private String method;

    @Column(name = "model_id")
    private UUID modelId;

    @Column(name = "detected_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime detectedAt;

    @Type(LinkReviewType.class)
    @Column(name = "review_state", nullable = false)
    private LinkReview reviewState = LinkReview.UNREVIEWED;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    public Long getLinkId() {
        return linkId;
    }

    public UUID getReportIdA() {
        return reportIdA;
    }

    public void setReportIdA(UUID reportIdA) {
        this.reportIdA = reportIdA;
    }

    public UUID getReportIdB() {
        return reportIdB;
    }

    public void setReportIdB(UUID reportIdB) {
        this.reportIdB = reportIdB;
    }

    public LinkType getLinkType() {
        return linkType;
    }

    public void setLinkType(LinkType linkType) {
        this.linkType = linkType;
    }

    public BigDecimal getSimilarity() {
        return similarity;
    }

    public void setSimilarity(BigDecimal similarity) {
        this.similarity = similarity;
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public UUID getModelId() {
        return modelId;
    }

    public void setModelId(UUID modelId) {
        this.modelId = modelId;
    }

    public LinkReview getReviewState() {
        return reviewState;
    }

    public void setReviewState(LinkReview reviewState) {
        this.reviewState = reviewState;
    }

    public UUID getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(UUID reviewedBy) {
        this.reviewedBy = reviewedBy;
    }
}
