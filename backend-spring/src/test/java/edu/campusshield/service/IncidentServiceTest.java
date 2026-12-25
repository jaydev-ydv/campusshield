package edu.campusshield.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.campusshield.domain.entity.CampusLocationEntity;
import edu.campusshield.domain.entity.EmergencyDispatchEntity;
import edu.campusshield.domain.entity.ReportCategoryEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.entity.ReportLocationDetailEntity;
import edu.campusshield.domain.enums.DispatchState;
import edu.campusshield.domain.enums.UserRole;
import edu.campusshield.repository.CaseAssignmentRepository;
import edu.campusshield.repository.EmergencyDispatchRepository;
import edu.campusshield.repository.EvidenceObjectRepository;
import edu.campusshield.repository.ReportLocationDetailRepository;
import edu.campusshield.repository.ReportNarrativeRepository;
import edu.campusshield.repository.ReportRepository;
import edu.campusshield.security.AppPrincipal;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IncidentServiceTest {

    @Mock
    private ReportRepository reportRepository;

    @Mock
    private EmergencyDispatchRepository dispatchRepository;

    @Mock
    private ReportLocationDetailRepository locationDetailRepository;

    @Mock
    private EvidenceObjectRepository evidenceRepository;

    @Mock
    private CaseAssignmentRepository assignmentRepository;

    @Mock
    private ReportNarrativeRepository narrativeRepository;

    @Mock
    private ReportService reportService;

    @Mock
    private TriageService triageService;

    @Mock
    private CaseService caseService;

    private IncidentService incidentService;

    @BeforeEach
    void setUp() {
        incidentService = new IncidentService(
                reportRepository,
                dispatchRepository,
                locationDetailRepository,
                evidenceRepository,
                assignmentRepository,
                narrativeRepository,
                reportService,
                triageService,
                caseService);
    }

    @Test
    void queueUsesBatchQueriesWithoutPerReportNPlusOneLookups() throws Exception {
        AppPrincipal security = new AppPrincipal(
                UUID.randomUUID(), UserRole.SECURITY, "sec@campus.edu", true, "Security");

        ReportEntity first = makeReport("CS-2026-AAA001");
        ReportEntity second = makeReport("CS-2026-BBB002");

        EmergencyDispatchEntity olderDispatch = new EmergencyDispatchEntity();
        olderDispatch.setReportId(first.getReportId());
        olderDispatch.setState(DispatchState.PENDING);

        EmergencyDispatchEntity newerDispatch = new EmergencyDispatchEntity();
        newerDispatch.setReportId(first.getReportId());
        newerDispatch.setState(DispatchState.ACKNOWLEDGED);

        ReportLocationDetailEntity locDetail = new ReportLocationDetailEntity();
        locDetail.setReportId(second.getReportId());

        when(reportRepository.findVisibleIncidents(
                        any(), anyBoolean(), anyCollection(), anyBoolean(), anyCollection(), any()))
                .thenReturn(List.of(first, second));
        when(dispatchRepository.findByReportIdInOrderByRaisedAtDesc(anyCollection()))
                .thenReturn(List.of(newerDispatch, olderDispatch));
        when(locationDetailRepository.findAllById(any()))
                .thenReturn(List.of(locDetail));
        when(evidenceRepository.countActiveByReportIds(anyCollection()))
                .thenReturn(List.<Object[]>of(new Object[] {first.getReportId(), 2L}));
        when(assignmentRepository.findAssignedReportIds(anyCollection()))
                .thenReturn(List.of(second.getReportId()));

        IncidentService.IncidentQueue queue = incidentService.queue(security, 100, 0, null);

        assertThat(queue.total()).isEqualTo(2);
        assertThat(queue.rows()).hasSize(2);
        assertThat(queue.rows().get(0).dispatch().getState()).isEqualTo(DispatchState.ACKNOWLEDGED);
        assertThat(queue.rows().get(0).evidenceCount()).isEqualTo(2L);
        assertThat(queue.rows().get(0).isAssigned()).isFalse();
        assertThat(queue.rows().get(1).locationDetail()).isSameAs(locDetail);
        assertThat(queue.rows().get(1).isAssigned()).isTrue();

        verify(reportRepository, never())
                .countVisibleIncidents(any(), anyBoolean(), anyCollection(), anyBoolean(), anyCollection());
        verify(dispatchRepository, never()).findTopByReportIdOrderByRaisedAtDesc(any());
        verify(locationDetailRepository, never()).findById(any());
        verify(evidenceRepository, never()).countByReportIdAndIsPurgedFalse(any());
        verify(assignmentRepository, never()).existsByReportIdAndIsActiveTrue(any());
    }

    @Test
    void queueSupportsRecentSortOrder() throws Exception {
        AppPrincipal admin = new AppPrincipal(
                UUID.randomUUID(), UserRole.ADMIN, "admin@campus.edu", true, "Admin");
        ReportEntity latest = makeReport("CS-2026-NEW001");

        when(reportRepository.findVisibleIncidentsRecent(
                        any(), anyBoolean(), anyCollection(), anyBoolean(), anyCollection(), any()))
                .thenReturn(List.of(latest));
        when(dispatchRepository.findByReportIdInOrderByRaisedAtDesc(anyCollection()))
                .thenReturn(List.of());
        when(locationDetailRepository.findAllById(any()))
                .thenReturn(List.of());
        when(evidenceRepository.countActiveByReportIds(anyCollection()))
                .thenReturn(List.of());
        when(assignmentRepository.findAssignedReportIds(anyCollection()))
                .thenReturn(List.of());

        IncidentService.IncidentQueue queue = incidentService.queue(admin, 100, 0, null, "recent");

        assertThat(queue.rows()).hasSize(1);
        assertThat(queue.rows().get(0).report().getPublicRef()).isEqualTo("CS-2026-NEW001");
        verify(reportRepository, never())
                .findVisibleIncidents(any(), anyBoolean(), anyCollection(), anyBoolean(), anyCollection(), any());
    }

    private static ReportEntity makeReport(String ref) throws Exception {
        ReportEntity report = new ReportEntity();
        setField(report, "reportId", UUID.randomUUID());
        report.setPublicRef(ref);
        CampusLocationEntity loc = new CampusLocationEntity();
        setField(loc, "locationId", 1);
        setField(loc, "code", "LOC-1");
        setField(loc, "name", "Main Gate");
        setField(report, "location", loc);
        ReportCategoryEntity cat = new ReportCategoryEntity();
        setField(report, "category", cat);
        return report;
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
