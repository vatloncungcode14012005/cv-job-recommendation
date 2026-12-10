package vn.tuyendung.backend.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;

import vn.tuyendung.backend.admin.dto.AdminTinDecisionResponse;
import vn.tuyendung.backend.admin.dto.AdminTinDetailResponse;
import vn.tuyendung.backend.admin.dto.AdminTinPendingPageResponse;
import vn.tuyendung.backend.job.entity.CapBacTin;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.job.entity.TinKyNang;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.job.repository.TinKyNangRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.job.service.JobAnalysisRequestedEvent;

@ExtendWith(MockitoExtension.class)
class AdminTinTuyenDungServiceTest {

    @Mock
    private TinTuyenDungRepository tinTuyenDungRepository;

    @Mock
    private TinKyNangRepository tinKyNangRepository;

    @Mock
    private CongTyRepository congTyRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private AdminTinTuyenDungService service;

    @BeforeEach
    void setUp() {
        service = new AdminTinTuyenDungService(
                tinTuyenDungRepository,
                tinKyNangRepository,
                congTyRepository,
                jdbcTemplate,
                applicationEventPublisher
        );
    }

    @Test
    void listPendingQueriesPendingStatusSortedBySubmittedAt() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        tin.setSubmittedAt(OffsetDateTime.parse("2026-12-05T01:00:00Z"));
        Page<TinTuyenDung> page = new PageImpl<>(List.of(tin), PageRequest.of(0, 20), 1);
        when(tinTuyenDungRepository.findByStatusOrderBySubmittedAtAscJobIdAsc(
                eq(TrangThaiTin.PENDING), any(Pageable.class))).thenReturn(page);
        when(congTyRepository.findAllById(List.of(5L))).thenReturn(List.of(company(5L, "Công ty Test")));
        stubDanhMuc(Map.of(1L, "Công nghệ thông tin"));

        AdminTinPendingPageResponse response = service.listPending(0, 20);

        assertThat(response.totalItems()).isEqualTo(1);
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).jobId()).isEqualTo(100L);
        assertThat(response.items().get(0).companyName()).isEqualTo("Công ty Test");
        assertThat(response.items().get(0).industryName()).isEqualTo("Công nghệ thông tin");
        assertThat(response.items().get(0).submittedAt())
                .isEqualTo(OffsetDateTime.parse("2026-12-05T01:00:00Z"));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(tinTuyenDungRepository).findByStatusOrderBySubmittedAtAscJobIdAsc(
                eq(TrangThaiTin.PENDING), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
    }

    @Test
    void listPendingClampsPageAndSize() {
        when(tinTuyenDungRepository.findByStatusOrderBySubmittedAtAscJobIdAsc(
                eq(TrangThaiTin.PENDING), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 100), 0));

        service.listPending(-3, 5000);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(tinTuyenDungRepository).findByStatusOrderBySubmittedAtAscJobIdAsc(
                eq(TrangThaiTin.PENDING), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void listPendingUsesDefaultSizeWhenNotPositive() {
        when(tinTuyenDungRepository.findByStatusOrderBySubmittedAtAscJobIdAsc(
                eq(TrangThaiTin.PENDING), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        service.listPending(0, 0);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(tinTuyenDungRepository).findByStatusOrderBySubmittedAtAscJobIdAsc(
                eq(TrangThaiTin.PENDING), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
    }

    @Test
    void getDetailReturnsFullContentWithCompanyAndSkills() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        tin.setMinExperience(new BigDecimal("2.0"));
        tin.setJobLevel(CapBacTin.MID);
        tin.setSalaryMin(new BigDecimal("1500"));
        tin.setSalaryMax(new BigDecimal("2500"));
        tin.setDeadline(LocalDate.now().plusDays(30));
        tin.setSubmittedAt(OffsetDateTime.parse("2026-12-05T01:00:00Z"));
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.findByJobId(100L))
                .thenReturn(List.of(link(100L, 7L, 2), link(100L, 9L, 1)));
        when(congTyRepository.findById(5L)).thenReturn(Optional.of(company(5L, "Công ty Test")));
        stubDanhMuc(Map.of(7L, "Java", 9L, "Spring Boot", 1L, "Công nghệ thông tin"));

        AdminTinDetailResponse response = service.getDetail(100L);

        assertThat(response.jobId()).isEqualTo(100L);
        assertThat(response.description()).isEqualTo("Mô tả công việc");
        assertThat(response.requiredSkills()).isEqualTo("Java, Spring Boot");
        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(response.industryName()).isEqualTo("Công nghệ thông tin");
        assertThat(response.company()).isNotNull();
        assertThat(response.company().name()).isEqualTo("Công ty Test");
        assertThat(response.skills()).hasSize(2);
        assertThat(response.skills().get(0).name()).isEqualTo("Java");
        assertThat(response.skills().get(0).weight()).isEqualTo(2);
        assertThat(response.submittedAt()).isEqualTo(OffsetDateTime.parse("2026-12-05T01:00:00Z"));
    }

    @Test
    void getDetailWorksWhenCompanyProfileMissing() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.findByJobId(100L)).thenReturn(List.of());
        when(congTyRepository.findById(5L)).thenReturn(Optional.empty());
        stubDanhMuc(Map.of(1L, "Công nghệ thông tin"));

        AdminTinDetailResponse response = service.getDetail(100L);

        assertThat(response.company()).isNull();
        assertThat(response.skills()).isEmpty();
    }

    @Test
    void getDetailThrows404WhenJobNotFound() {
        when(tinTuyenDungRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDetail(999L))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(authException.getCode()).isEqualTo("TIN_NOT_FOUND");
                });
    }

    @Test
    void approveMovesPendingToApprovedWithDefaultDeadline() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        tin.setRejectReason("lý do cũ");
        tin.setDeadline(null);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        LocalDate expectedDeadline = LocalDate.now().plusDays(30);
        AdminTinDecisionResponse response = service.approve(100L, null);

        assertThat(response.status()).isEqualTo("APPROVED");
        assertThat(response.rejectReason()).isNull();
        assertThat(response.approvedAt()).isNotNull();
        assertThat(response.deadline()).isEqualTo(expectedDeadline);
        assertThat(response.analysis()).isNotNull();
        assertThat(response.analysis().jobId()).isEqualTo(100L);
        assertThat(response.analysis().status()).isEqualTo("QUEUED");
        verify(applicationEventPublisher).publishEvent(new JobAnalysisRequestedEvent(100L));
        ArgumentCaptor<TinTuyenDung> captor = ArgumentCaptor.forClass(TinTuyenDung.class);
        verify(tinTuyenDungRepository).save(captor.capture());
        TinTuyenDung saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(TrangThaiTin.APPROVED);
        assertThat(saved.getApprovedAt()).isNotNull();
        assertThat(saved.getRejectReason()).isNull();
        assertThat(saved.getDeadline()).isEqualTo(expectedDeadline);
    }

    @Test
    void approveKeepsExistingFutureDeadline() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        LocalDate futureDeadline = LocalDate.now().plusDays(60);
        tin.setDeadline(futureDeadline);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AdminTinDecisionResponse response = service.approve(100L, null);

        assertThat(response.deadline()).isEqualTo(futureDeadline);
    }

    @Test
    void approveReplacesPastDeadlineWithDefault() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        tin.setDeadline(LocalDate.now().minusDays(1));
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AdminTinDecisionResponse response = service.approve(100L, null);

        assertThat(response.deadline()).isEqualTo(LocalDate.now().plusDays(30));
    }

    @Test
    void approveUsesExplicitDeadlineFromAdmin() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        LocalDate deadline = LocalDate.now().plusDays(10);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AdminTinDecisionResponse response = service.approve(100L, deadline);

        assertThat(response.deadline()).isEqualTo(deadline);
    }

    @Test
    void approveRejectsPastDeadlineFromAdmin() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));

        assertThatThrownBy(() -> service.approve(100L, LocalDate.now().minusDays(1)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(authException.getCode()).isEqualTo("TIN_INVALID_DEADLINE");
                });
    }

    @Test
    void approveRejectsJobNotPending() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.DRAFT);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));

        assertThatThrownBy(() -> service.approve(100L, null))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(authException.getCode()).isEqualTo("TIN_NOT_PENDING");
                    assertThat(authException.getMessage()).isEqualTo("Tin không ở trạng thái chờ duyệt.");
                });
    }

    @Test
    void approveThrows404WhenJobNotFound() {
        when(tinTuyenDungRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(999L, null))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(authException.getCode()).isEqualTo("TIN_NOT_FOUND");
                });
    }

    @Test
    void rejectMovesPendingToRejectedWithTrimmedReason() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AdminTinDecisionResponse response = service.reject(100L, "  Mô tả quá sơ sài  ");

        assertThat(response.status()).isEqualTo("REJECTED");
        assertThat(response.rejectReason()).isEqualTo("Mô tả quá sơ sài");
        assertThat(response.analysis()).isNull();
        ArgumentCaptor<TinTuyenDung> captor = ArgumentCaptor.forClass(TinTuyenDung.class);
        verify(tinTuyenDungRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(TrangThaiTin.REJECTED);
        assertThat(captor.getValue().getRejectReason()).isEqualTo("Mô tả quá sơ sài");
    }

    @Test
    void rejectWithoutReasonThrows400() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.PENDING);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));

        for (String reason : new String[] { null, "", "   " }) {
            assertThatThrownBy(() -> service.reject(100L, reason))
                    .isInstanceOf(AuthException.class)
                    .satisfies(ex -> {
                        AuthException authException = (AuthException) ex;
                        assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                        assertThat(authException.getCode()).isEqualTo("TIN_REJECT_REASON_REQUIRED");
                        assertThat(authException.getMessage()).isEqualTo("Vui lòng nhập lý do từ chối.");
                    });
        }
    }

    @Test
    void rejectRejectsJobNotPending() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.APPROVED);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));

        assertThatThrownBy(() -> service.reject(100L, "lý do"))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(authException.getCode()).isEqualTo("TIN_NOT_PENDING");
                });
    }

    @Test
    void rejectThrows404WhenJobNotFound() {
        when(tinTuyenDungRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reject(999L, "lý do"))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(authException.getCode()).isEqualTo("TIN_NOT_FOUND");
                });
    }

    /**
     * Trả về các hàng {@code danh_muc} cho mọi câu query của {@link JdbcTemplate}; service lọc
     * theo id nên việc trả thừa hàng không làm sai kết quả.
     */
    private void stubDanhMuc(Map<Long, String> rows) {
        List<ResultSet> resultSets = rows.entrySet().stream().map(entry -> {
            ResultSet row = mock(ResultSet.class);
            try {
                when(row.getLong(1)).thenReturn(entry.getKey());
                when(row.getString(2)).thenReturn(entry.getValue());
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
            return row;
        }).toList();

        doAnswer(invocation -> {
            RowCallbackHandler handler = invocation.getArgument(1);
            for (ResultSet row : resultSets) {
                handler.processRow(row);
            }
            return null;
        }).when(jdbcTemplate).query(anyString(), any(RowCallbackHandler.class), any(Object[].class));
    }

    private static TinTuyenDung tin(Long jobId, TrangThaiTin status) {
        TinTuyenDung tin = new TinTuyenDung();
        tin.setJobId(jobId);
        tin.setCompanyId(5L);
        tin.setTitle("Lập trình viên Java");
        tin.setDescription("Mô tả công việc");
        tin.setRequiredSkills("Java, Spring Boot");
        tin.setLocation("Hà Nội");
        tin.setWorkType(HinhThucLamViec.FULLTIME);
        tin.setIndustryId(1L);
        tin.setStatus(status);
        tin.setViewCount(0);
        tin.setCreatedAt(OffsetDateTime.parse("2026-12-04T00:00:00Z"));
        tin.setUpdatedAt(OffsetDateTime.parse("2026-12-05T00:00:00Z"));
        return tin;
    }

    private static TinKyNang link(Long jobId, Long categoryId, int weight) {
        TinKyNang link = new TinKyNang(jobId, categoryId, weight);
        link.setCreatedAt(OffsetDateTime.parse("2026-12-04T00:00:00Z"));
        link.setUpdatedAt(OffsetDateTime.parse("2026-12-04T00:00:00Z"));
        return link;
    }

    private static CongTy company(Long companyId, String name) {
        CongTy company = new CongTy();
        company.setCompanyId(companyId);
        company.setAccountId(1L);
        company.setName(name);
        company.setAddress("Hà Nội");
        return company;
    }
}
