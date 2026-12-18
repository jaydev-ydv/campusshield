package edu.campusshield.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "submission_quota", schema = "identity")
@IdClass(SubmissionQuotaEntity.QuotaId.class)
public class SubmissionQuotaEntity {

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Id
    @Column(name = "quota_date", nullable = false)
    private LocalDate quotaDate;

    @Column(name = "submitted_count", nullable = false)
    private short submittedCount = 0;

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public LocalDate getQuotaDate() {
        return quotaDate;
    }

    public void setQuotaDate(LocalDate quotaDate) {
        this.quotaDate = quotaDate;
    }

    public short getSubmittedCount() {
        return submittedCount;
    }

    public void setSubmittedCount(short submittedCount) {
        this.submittedCount = submittedCount;
    }

    public static class QuotaId implements Serializable {
        private UUID userId;
        private LocalDate quotaDate;

        public QuotaId() {}

        public QuotaId(UUID userId, LocalDate quotaDate) {
            this.userId = userId;
            this.quotaDate = quotaDate;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof QuotaId quotaId)) return false;
            return Objects.equals(userId, quotaId.userId) && Objects.equals(quotaDate, quotaId.quotaDate);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, quotaDate);
        }
    }
}
