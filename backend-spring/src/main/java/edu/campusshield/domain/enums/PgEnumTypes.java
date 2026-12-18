package edu.campusshield.domain.enums;

public final class PgEnumTypes {

    private PgEnumTypes() {}

    public static final class UserRoleType extends PostgresEnumUserType<UserRole> {
        public UserRoleType() {
            super(UserRole.class, "public.user_role");
        }
    }

    public static final class ReportKindType extends PostgresEnumUserType<ReportKind> {
        public ReportKindType() {
            super(ReportKind.class, "public.report_kind");
        }
    }

    public static final class SubmissionModeType extends PostgresEnumUserType<SubmissionMode> {
        public SubmissionModeType() {
            super(SubmissionMode.class, "public.submission_mode");
        }
    }

    public static final class ReporterRelationshipType extends PostgresEnumUserType<ReporterRelationship> {
        public ReporterRelationshipType() {
            super(ReporterRelationship.class, "public.reporter_relationship");
        }
    }

    public static final class ReportStatusType extends PostgresEnumUserType<ReportStatus> {
        public ReportStatusType() {
            super(ReportStatus.class, "public.report_status");
        }
    }

    public static final class ResolutionReasonType extends PostgresEnumUserType<ResolutionReason> {
        public ResolutionReasonType() {
            super(ResolutionReason.class, "public.report_resolution_reason");
        }
    }

    public static final class RiskBandType extends PostgresEnumUserType<RiskBand> {
        public RiskBandType() {
            super(RiskBand.class, "public.risk_band");
        }
    }

    public static final class CoordinateStatusType extends PostgresEnumUserType<CoordinateStatus> {
        public CoordinateStatusType() {
            super(CoordinateStatus.class, "public.coordinate_status");
        }
    }

    public static final class DispatchStateType extends PostgresEnumUserType<DispatchState> {
        public DispatchStateType() {
            super(DispatchState.class, "public.dispatch_state");
        }
    }

    public static final class LocationResolutionType extends PostgresEnumUserType<LocationResolution> {
        public LocationResolutionType() {
            super(LocationResolution.class, "public.location_resolution");
        }
    }

    public static final class LocationSignalSourceType extends PostgresEnumUserType<LocationSignalSource> {
        public LocationSignalSourceType() {
            super(LocationSignalSource.class, "public.location_signal_source");
        }
    }

    public static final class StorageBackendType extends PostgresEnumUserType<StorageBackend> {
        public StorageBackendType() {
            super(StorageBackend.class, "public.storage_backend");
        }
    }

    public static final class LinkTypeType extends PostgresEnumUserType<LinkType> {
        public LinkTypeType() {
            super(LinkType.class, "public.link_type");
        }
    }

    public static final class LinkReviewType extends PostgresEnumUserType<LinkReview> {
        public LinkReviewType() {
            super(LinkReview.class, "public.link_review");
        }
    }

    public static final class MlTaskType extends PostgresEnumUserType<MlTask> {
        public MlTaskType() {
            super(MlTask.class, "public.ml_task");
        }
    }

    public static final class ModelFamilyType extends PostgresEnumUserType<ModelFamily> {
        public ModelFamilyType() {
            super(ModelFamily.class, "public.model_family");
        }
    }

    public static final class NotificationAudienceType extends PostgresEnumUserType<NotificationAudience> {
        public NotificationAudienceType() {
            super(NotificationAudience.class, "public.notification_audience");
        }
    }

    public static final class NotificationCategoryType extends PostgresEnumUserType<NotificationCategory> {
        public NotificationCategoryType() {
            super(NotificationCategory.class, "public.notification_category");
        }
    }

    public static final class DeliveryStateType extends PostgresEnumUserType<DeliveryState> {
        public DeliveryStateType() {
            super(DeliveryState.class, "public.delivery_state");
        }
    }

    public static final class AuditOutcomeType extends PostgresEnumUserType<AuditOutcome> {
        public AuditOutcomeType() {
            super(AuditOutcome.class, "public.audit_outcome");
        }
    }

    public static final class PolicyOriginType extends PostgresEnumUserType<PolicyOrigin> {
        public PolicyOriginType() {
            super(PolicyOrigin.class, "public.policy_origin");
        }
    }
}
