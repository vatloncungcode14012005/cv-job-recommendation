package vn.tuyendung.backend.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;

import vn.tuyendung.backend.job.dto.TinKyNangRequest;
import vn.tuyendung.backend.job.dto.TinTuyenDungPageResponse;
import vn.tuyendung.backend.job.dto.TinTuyenDungRequest;
import vn.tuyendung.backend.job.dto.TinTuyenDungResponse;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.job.entity.TinKyNang;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.recommendation.repository.KetQuaGoiYRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.job.repository.TinKyNangRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;

@ExtendWith(MockitoExtension.class)
class TinTuyenDungServiceTest {

    @Mock
    private TinTuyenDungRepository tinTuyenDungRepository;

    @Mock
    private TinKyNangRepository tinKyNangRepository;

    @Mock
    private CongTyRepository congTyRepository;

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    @Mock
    private KetQuaGoiYRepository ketQuaGoiYRepository;

    @Mock
    private HoSoUngTuyenRepository hoSoUngTuyenRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    private TinTuyenDungService service;

    @BeforeEach
    void setUp() {
        service = new TinTuyenDungService(
                tinTuyenDungRepository,
                tinKyNangRepository,
                congTyRepository,
                taiKhoanRepository,
                ketQuaGoiYRepository,
                hoSoUngTuyenRepository,
                jdbcTemplate
        );
    }

    @Test
    void createsDraftWithCompanyOfAccount() {
        employerAccount();
        companyProfile();
        industryValid(1L);
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class))).thenAnswer(invocation -> {
            TinTuyenDung saved = invocation.getArgument(0);
            saved.setJobId(100L);
            return saved;
        });

        TinTuyenDungResponse response = service.create(1L, request(null));

        assertThat(response.jobId()).isEqualTo(100L);
        assertThat(response.companyId()).isEqualTo(5L);
        assertThat(response.status()).isEqualTo("DRAFT");
        assertThat(response.title()).isEqualTo("Lập trình viên Java");
        assertThat(response.workType()).isEqualTo("FULLTIME");
        assertThat(response.jobLevel()).isEqualTo("MID");
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
        assertThat(response.skills()).isEmpty();
    }

    @Test
    void requiresCompanyProfileBeforeCreatingDraft() {
        employerAccount();
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(1L, request(null)))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_COMPANY_REQUIRED");
    }

    @Test
    void rejectsCandidateAccount() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(VaiTroTaiKhoan.CANDIDATE)));

        assertThatThrownBy(() -> service.create(1L, request(null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void rejectsMissingAccount() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(1L, request(null)))
                .isInstanceOf(AuthException.class);
    }

    @Test
    void rejectsInvalidIndustry() {
        employerAccount();
        companyProfile();
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(999L))).thenReturn(0);
        TinTuyenDungRequest request = request(null);
        request.setIndustryId(999L);

        assertThatThrownBy(() -> service.create(1L, request))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_INDUSTRY_INVALID");
    }

    @Test
    void rejectsInvalidSkill() {
        employerAccount();
        companyProfile();
        industryValid(1L);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(7L))).thenReturn(0);

        TinTuyenDungRequest request = request(List.of(new TinKyNangRequest(7L, 2)));

        assertThatThrownBy(() -> service.create(1L, request))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_SKILL_INVALID");
        verify(tinTuyenDungRepository, never()).save(any(TinTuyenDung.class));
    }

    @Test
    void rejectsInvertedSalary() {
        employerAccount();
        companyProfile();
        industryValid(1L);
        TinTuyenDungRequest request = request(null);
        request.setSalaryMin(new BigDecimal("3000"));
        request.setSalaryMax(new BigDecimal("2000"));

        assertThatThrownBy(() -> service.create(1L, request))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_INVALID_SALARY");
    }

    @Test
    void rejectsPastDeadline() {
        employerAccount();
        companyProfile();
        industryValid(1L);
        TinTuyenDungRequest request = request(null);
        request.setDeadline(LocalDate.now().minusDays(1));

        assertThatThrownBy(() -> service.create(1L, request))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_INVALID_DEADLINE");
    }

    @Test
    void savesDedupedSkillsWhenCreatingDraft() {
        employerAccount();
        companyProfile();
        industryValid(1L);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(7L), eq(8L))).thenReturn(2);
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class))).thenAnswer(invocation -> {
            TinTuyenDung saved = invocation.getArgument(0);
            saved.setJobId(100L);
            return saved;
        });
        when(tinKyNangRepository.findByJobId(100L)).thenReturn(List.of(
                new TinKyNang(100L, 7L, 2),
                new TinKyNang(100L, 8L, 3)
        ));

        TinTuyenDungRequest request = request(List.of(
                new TinKyNangRequest(7L, 2),
                new TinKyNangRequest(8L, 3),
                new TinKyNangRequest(7L, 1)
        ));

        TinTuyenDungResponse response = service.create(1L, request);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<TinKyNang>> captor = ArgumentCaptor.forClass(List.class);
        verify(tinKyNangRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue().get(0).getCategoryId()).isEqualTo(7L);
        assertThat(captor.getValue().get(0).getWeight()).isEqualTo(2);
        assertThat(response.skills()).hasSize(2);
        assertThat(response.skills().get(0).categoryId()).isEqualTo(7L);
    }

    @Test
    void updateRejectsNonDraftJob() {
        employerAccount();
        companyProfile();
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L))
                .thenReturn(Optional.of(draft(100L, TrangThaiTin.PENDING)));

        assertThatThrownBy(() -> service.update(1L, 100L, request(null)))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_NOT_EDITABLE");
        verify(tinTuyenDungRepository, never()).save(any(TinTuyenDung.class));
    }

    @Test
    void updateRejectsJobOfAnotherCompany() {
        employerAccount();
        companyProfile();
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(1L, 100L, request(null)))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_NOT_FOUND");
    }

    @Test
    void updateReplacesSkillList() {
        employerAccount();
        companyProfile();
        industryValid(1L);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(9L))).thenReturn(1);
        TinTuyenDung tin = draft(100L, TrangThaiTin.DRAFT);
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.of(tin));
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TinTuyenDungResponse response = service.update(1L, 100L,
                request(List.of(new TinKyNangRequest(9L, 1))));

        verify(tinKyNangRepository).deleteByJobId(100L);
        verify(tinKyNangRepository).saveAll(any());
        assertThat(response.status()).isEqualTo("DRAFT");
        assertThat(tin.getTitle()).isEqualTo("Lập trình viên Java");
    }

    @Test
    void deleteRejectsNonDraftJob() {
        employerAccount();
        companyProfile();
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L))
                .thenReturn(Optional.of(draft(100L, TrangThaiTin.APPROVED)));

        assertThatThrownBy(() -> service.delete(1L, 100L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_NOT_EDITABLE");
        verify(tinTuyenDungRepository, never()).delete(any(TinTuyenDung.class));
    }

    @Test
    void deleteRemovesDraftOfOwnCompany() {
        employerAccount();
        companyProfile();
        TinTuyenDung tin = draft(100L, TrangThaiTin.DRAFT);
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.of(tin));

        service.delete(1L, 100L);

        verify(tinTuyenDungRepository).delete(tin);
    }

    @Test
    void getRejectsJobOfAnotherCompany() {
        employerAccount();
        companyProfile();
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(1L, 100L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_NOT_FOUND");
    }

    @Test
    void submitMovesDraftToPending() {
        employerAccount();
        companyProfile();
        TinTuyenDung tin = draft(100L, TrangThaiTin.DRAFT);
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.countByJobId(100L)).thenReturn(2L);
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TinTuyenDungResponse response = service.submit(1L, 100L);

        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(tin.getStatus()).isEqualTo(TrangThaiTin.PENDING);
        assertThat(tin.getSubmittedAt()).isNotNull();
        assertThat(tin.getRejectReason()).isNull();
    }

    @Test
    void submitResubmitsRejectedJobAndClearsReason() {
        employerAccount();
        companyProfile();
        TinTuyenDung tin = draft(100L, TrangThaiTin.REJECTED);
        tin.setRejectReason("Thiếu mô tả");
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.countByJobId(100L)).thenReturn(1L);
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TinTuyenDungResponse response = service.submit(1L, 100L);

        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(tin.getRejectReason()).isNull();
        assertThat(tin.getSubmittedAt()).isNotNull();
    }

    @Test
    void submitRejectsJobWithoutSkill() {
        employerAccount();
        companyProfile();
        TinTuyenDung tin = draft(100L, TrangThaiTin.DRAFT);
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.countByJobId(100L)).thenReturn(0L);

        assertThatThrownBy(() -> service.submit(1L, 100L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_SKILL_REQUIRED");
        verify(tinTuyenDungRepository, never()).save(any(TinTuyenDung.class));
    }

    @Test
    void submitRejectsMissingRequiredFields() {
        employerAccount();
        companyProfile();
        TinTuyenDung tin = draft(100L, TrangThaiTin.DRAFT);
        tin.setDescription("   ");
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.of(tin));

        assertThatThrownBy(() -> service.submit(1L, 100L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_REQUIRED_FIELDS");
    }

    @Test
    void submitRejectsMissingRequiredSkills() {
        employerAccount();
        companyProfile();
        TinTuyenDung tin = draft(100L, TrangThaiTin.DRAFT);
        tin.setRequiredSkills("   ");
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.of(tin));

        assertThatThrownBy(() -> service.submit(1L, 100L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_REQUIRED_FIELDS");
    }

    @Test
    void submitRejectsNonSubmittableStatus() {
        employerAccount();
        companyProfile();
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L))
                .thenReturn(Optional.of(draft(100L, TrangThaiTin.PENDING)));

        assertThatThrownBy(() -> service.submit(1L, 100L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_NOT_SUBMITTABLE");
    }

    @Test
    void submitRejectsJobOfAnotherCompany() {
        employerAccount();
        companyProfile();
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submit(1L, 100L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_NOT_FOUND");
    }

    @Test
    void updateAllowsRejectedJob() {
        employerAccount();
        companyProfile();
        industryValid(1L);
        TinTuyenDung tin = draft(100L, TrangThaiTin.REJECTED);
        tin.setRejectReason("Thiếu mô tả");
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.of(tin));
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TinTuyenDungResponse response = service.update(1L, 100L, request(null));

        assertThat(response.status()).isEqualTo("REJECTED");
        assertThat(tin.getTitle()).isEqualTo("Lập trình viên Java");
    }

    @Test
    void closeApprovedJobMovesToClosedAndInvalidatesRecommendations() {
        employerAccount();
        companyProfile();
        TinTuyenDung tin = draft(100L, TrangThaiTin.APPROVED);
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.of(tin));
        when(tinTuyenDungRepository.save(any(TinTuyenDung.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TinTuyenDungResponse response = service.close(1L, 100L);

        assertThat(response.status()).isEqualTo("CLOSED");
        assertThat(tin.getStatus()).isEqualTo(TrangThaiTin.CLOSED);
        verify(ketQuaGoiYRepository)
                .danhDauCanTinhLaiTheoJob(eq(100L), any(OffsetDateTime.class));
    }

    @Test
    void closeRejectsNonApprovedJob() {
        employerAccount();
        companyProfile();
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L))
                .thenReturn(Optional.of(draft(100L, TrangThaiTin.DRAFT)));

        assertThatThrownBy(() -> service.close(1L, 100L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_NOT_CLOSABLE");
        verify(ketQuaGoiYRepository, never())
                .danhDauCanTinhLaiTheoJob(any(), any());
    }

    @Test
    void listReturnsOwnJobsWithStatusAndApplicationCounts() {
        employerAccount();
        companyProfile();
        TinTuyenDung approved = draft(100L, TrangThaiTin.APPROVED);
        TinTuyenDung rejected = draft(101L, TrangThaiTin.REJECTED);
        rejected.setRejectReason("Thiếu mô tả công việc");
        Page<TinTuyenDung> page = new PageImpl<>(List.of(approved, rejected), PageRequest.of(0, 20), 2);
        when(tinTuyenDungRepository.findByCompanyIdOrderByApplicationCountDesc(eq(5L), any(Pageable.class)))
                .thenReturn(page);
        when(hoSoUngTuyenRepository.demHoSoTheoJobIds(List.of(100L, 101L)))
                .thenReturn(Map.of(100L, 3L, 101L, 0L));

        TinTuyenDungPageResponse response = service.list(1L, null, 0, 20);

        assertThat(response.items()).hasSize(2);
        assertThat(response.items().get(0).jobId()).isEqualTo(100L);
        assertThat(response.items().get(0).status()).isEqualTo("APPROVED");
        assertThat(response.items().get(0).applicationCount()).isEqualTo(3L);
        assertThat(response.items().get(1).applicationCount()).isZero();
        assertThat(response.items().get(1).rejectReason()).isEqualTo("Thiếu mô tả công việc");
        assertThat(response.totalItems()).isEqualTo(2);
        assertThat(response.totalPages()).isEqualTo(1);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(20);
    }

    @Test
    void listFiltersByStatus() {
        employerAccount();
        companyProfile();
        TinTuyenDung pending = draft(100L, TrangThaiTin.PENDING);
        when(tinTuyenDungRepository.findByCompanyIdAndStatusOrderByApplicationCountDesc(
                eq(5L), eq("PENDING"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(pending), PageRequest.of(0, 20), 1));
        when(hoSoUngTuyenRepository.demHoSoTheoJobIds(List.of(100L))).thenReturn(Map.of(100L, 1L));

        TinTuyenDungPageResponse response = service.list(1L, "pending", 0, 20);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).status()).isEqualTo("PENDING");
        assertThat(response.items().get(0).applicationCount()).isEqualTo(1L);
        verify(tinTuyenDungRepository, never())
                .findByCompanyIdOrderByApplicationCountDesc(any(), any());
    }

    @Test
    void listRejectsUnknownStatus() {
        employerAccount();
        companyProfile();

        assertThatThrownBy(() -> service.list(1L, "KHONG_CO", 0, 20))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_INVALID_STATUS");
        verify(tinTuyenDungRepository, never())
                .findByCompanyIdOrderByApplicationCountDesc(any(), any());
    }

    @Test
    void listRequiresCompanyProfile() {
        employerAccount();
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(1L, null, 0, 20))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_COMPANY_REQUIRED");
    }

    @Test
    void listReturnsEmptyPageWhenCompanyHasNoJob() {
        employerAccount();
        companyProfile();
        when(tinTuyenDungRepository.findByCompanyIdOrderByApplicationCountDesc(eq(5L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        TinTuyenDungPageResponse response = service.list(1L, null, 0, 20);

        assertThat(response.items()).isEmpty();
        assertThat(response.totalItems()).isZero();
    }

    @Test
    void listClampsPageAndSize() {
        employerAccount();
        companyProfile();
        when(tinTuyenDungRepository.findByCompanyIdOrderByApplicationCountDesc(eq(5L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(1L, null, -2, 500);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(tinTuyenDungRepository)
                .findByCompanyIdOrderByApplicationCountDesc(eq(5L), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    }

    private void employerAccount() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(VaiTroTaiKhoan.EMPLOYER)));
    }

    private void companyProfile() {
        CongTy company = new CongTy();
        company.setCompanyId(5L);
        company.setAccountId(1L);
        company.setName("Công ty Test");
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.of(company));
    }

    private void industryValid(Long industryId) {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(industryId))).thenReturn(1);
    }

    private TinTuyenDungRequest request(List<TinKyNangRequest> skills) {
        TinTuyenDungRequest request = new TinTuyenDungRequest();
        request.setTitle("  Lập trình viên Java  ");
        request.setDescription("Mô tả công việc");
        request.setRequiredSkills("Java, Spring Boot");
        request.setMinExperience(new BigDecimal("2.0"));
        request.setJobLevel("MID");
        request.setLocation("  Hà Nội  ");
        request.setSalaryMin(new BigDecimal("1500"));
        request.setSalaryMax(new BigDecimal("2500"));
        request.setWorkType("FULLTIME");
        request.setDeadline(LocalDate.now().plusDays(30));
        request.setIndustryId(1L);
        request.setSkills(skills);
        return request;
    }

    private static TinTuyenDung draft(Long jobId, TrangThaiTin status) {
        TinTuyenDung tin = new TinTuyenDung();
        tin.setJobId(jobId);
        tin.setCompanyId(5L);
        tin.setTitle("Lập trình viên Java");
        tin.setDescription("Mô tả công việc");
        tin.setRequiredSkills("Có kinh nghiệm Java, Spring Boot");
        tin.setLocation("Hà Nội");
        tin.setWorkType(HinhThucLamViec.FULLTIME);
        tin.setIndustryId(1L);
        tin.setStatus(status);
        tin.setViewCount(0);
        tin.setCreatedAt(OffsetDateTime.parse("2026-12-05T00:00:00Z"));
        tin.setUpdatedAt(OffsetDateTime.parse("2026-12-05T00:00:00Z"));
        return tin;
    }

    private static TaiKhoan account(VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("user@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }
}
