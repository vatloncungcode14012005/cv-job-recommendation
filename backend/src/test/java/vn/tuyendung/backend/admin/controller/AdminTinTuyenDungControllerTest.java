package vn.tuyendung.backend.admin.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.admin.dto.AdminTinDecisionResponse;
import vn.tuyendung.backend.admin.dto.AdminTinDetailResponse;
import vn.tuyendung.backend.admin.dto.AdminTinPendingListItemResponse;
import vn.tuyendung.backend.admin.dto.AdminTinPendingPageResponse;
import vn.tuyendung.backend.job.dto.TinKyNangResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.admin.service.AdminTinTuyenDungService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(AdminTinTuyenDungController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AdminTinTuyenDungControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private AdminTinTuyenDungService adminTinTuyenDungService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void pendingListReturns200ForAdmin() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        when(adminTinTuyenDungService.list(null, 0, 20)).thenReturn(pendingPage());

        mockMvc.perform(get("/api/v1/admin/jobs")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].jobId").value(100))
                .andExpect(jsonPath("$.items[0].companyName").value("Công ty Test"))
                .andExpect(jsonPath("$.items[0].industryName").value("Công nghệ thông tin"))
                .andExpect(jsonPath("$.items[0].submittedAt").value("2026-12-05T01:00:00Z"));
    }

    @Test
    void listFiltersByStatus() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        when(adminTinTuyenDungService.list(TrangThaiTin.APPROVED, 0, 20)).thenReturn(pendingPage());

        mockMvc.perform(get("/api/v1/admin/jobs")
                        .param("status", "APPROVED")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void pendingListPassesPagingParameters() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        when(adminTinTuyenDungService.list(null, 2, 5)).thenReturn(pendingPage());

        mockMvc.perform(get("/api/v1/admin/jobs")
                        .param("page", "2")
                        .param("size", "5")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void detailReturns200WithFullContent() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        when(adminTinTuyenDungService.getDetail(100L)).thenReturn(detail());

        mockMvc.perform(get("/api/v1/admin/jobs/100")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Mô tả công việc"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.company.name").value("Công ty Test"))
                .andExpect(jsonPath("$.skills[0].name").value("Java"));
    }

    @Test
    void detailReturns404WhenJobNotFound() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        when(adminTinTuyenDungService.getDetail(999L))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));

        mockMvc.perform(get("/api/v1/admin/jobs/999")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TIN_NOT_FOUND"));
    }

    @Test
    void approveReturns200ForAdmin() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        when(adminTinTuyenDungService.approve(100L, null)).thenReturn(decision(
                "APPROVED", LocalDate.now().plusDays(30), OffsetDateTime.parse("2026-12-07T02:00:00Z"), null,
                new AdminTinDecisionResponse.Analysis(100L, "QUEUED")));

        mockMvc.perform(post("/api/v1/admin/jobs/100/approve")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value(100))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.deadline").value(LocalDate.now().plusDays(30).toString()))
                .andExpect(jsonPath("$.approvedAt").value("2026-12-07T02:00:00Z"))
                .andExpect(jsonPath("$.rejectReason").value(nullValue()))
                .andExpect(jsonPath("$.analysis.jobId").value(100))
                .andExpect(jsonPath("$.analysis.status").value("QUEUED"));
    }

    @Test
    void approveAcceptsExplicitDeadline() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        LocalDate deadline = LocalDate.now().plusDays(15);
        when(adminTinTuyenDungService.approve(100L, deadline)).thenReturn(decision(
                "APPROVED", deadline, OffsetDateTime.parse("2026-12-07T02:00:00Z"), null,
                new AdminTinDecisionResponse.Analysis(100L, "QUEUED")));

        mockMvc.perform(post("/api/v1/admin/jobs/100/approve")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deadline\":\"" + deadline + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deadline").value(deadline.toString()));
    }

    @Test
    void approveReturns409WhenJobNotPending() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        when(adminTinTuyenDungService.approve(100L, null))
                .thenThrow(new AuthException(HttpStatus.CONFLICT, "TIN_NOT_PENDING",
                        "Tin không ở trạng thái chờ duyệt."));

        mockMvc.perform(post("/api/v1/admin/jobs/100/approve")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("TIN_NOT_PENDING"));
    }

    @Test
    void rejectReturns200WithReasonForAdmin() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        when(adminTinTuyenDungService.reject(eq(100L), eq("Mô tả quá sơ sài"))).thenReturn(decision(
                "REJECTED", LocalDate.now().plusDays(30), null, "Mô tả quá sơ sài", null));

        mockMvc.perform(post("/api/v1/admin/jobs/100/reject")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Mô tả quá sơ sài\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("Mô tả quá sơ sài"))
                .andExpect(jsonPath("$.approvedAt").value(nullValue()));
    }

    @Test
    void rejectWithoutReasonReturns400() throws Exception {
        authenticateAs(VaiTroTaiKhoan.ADMIN);
        when(adminTinTuyenDungService.reject(eq(100L), eq("")))
                .thenThrow(new AuthException(HttpStatus.BAD_REQUEST, "TIN_REJECT_REASON_REQUIRED",
                        "Vui lòng nhập lý do từ chối."));

        mockMvc.perform(post("/api/v1/admin/jobs/100/reject")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("TIN_REJECT_REASON_REQUIRED"))
                .andExpect(jsonPath("$.error.message").value("Vui lòng nhập lý do từ chối."));
    }

    @Test
    void employerCannotApproveJob() throws Exception {
        authenticateAs(VaiTroTaiKhoan.EMPLOYER);

        mockMvc.perform(post("/api/v1/admin/jobs/100/approve")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void employerCannotReachAdminJobsApi() throws Exception {
        authenticateAs(VaiTroTaiKhoan.EMPLOYER);

        mockMvc.perform(get("/api/v1/admin/jobs")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void candidateCannotReachAdminJobsApi() throws Exception {
        authenticateAs(VaiTroTaiKhoan.CANDIDATE);

        mockMvc.perform(get("/api/v1/admin/jobs/100")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void missingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/jobs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_UNAUTHORIZED"));
    }

    private void authenticateAs(VaiTroTaiKhoan role) {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt(role));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(role)));
    }

    private static Jwt jwt(VaiTroTaiKhoan role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject("1")
                .claim("email", "admin@example.com")
                .claim("role", role.name())
                .build();
    }

    private static TaiKhoan account(VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("admin@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }

    private static AdminTinDecisionResponse decision(
            String status, LocalDate deadline, OffsetDateTime approvedAt, String rejectReason,
            AdminTinDecisionResponse.Analysis analysis) {
        return new AdminTinDecisionResponse(
                100L,
                status,
                deadline,
                approvedAt,
                rejectReason,
                OffsetDateTime.parse("2026-12-07T02:00:00Z"),
                analysis
        );
    }

    private static AdminTinPendingPageResponse pendingPage() {
        return new AdminTinPendingPageResponse(
                List.of(new AdminTinPendingListItemResponse(
                        100L,
                        "Lập trình viên Java",
                        5L,
                        "Công ty Test",
                        1L,
                        "Công nghệ thông tin",
                        "Hà Nội",
                        "MID",
                        "FULLTIME",
                        LocalDate.now().plusDays(30),
                        OffsetDateTime.parse("2026-12-05T01:00:00Z")
                )),
                0,
                20,
                1,
                1
        );
    }

    private static AdminTinDetailResponse detail() {
        return new AdminTinDetailResponse(
                100L,
                "Lập trình viên Java",
                "Mô tả công việc",
                "Java, Spring Boot",
                new BigDecimal("2.0"),
                "MID",
                "Hà Nội",
                new BigDecimal("1500"),
                new BigDecimal("2500"),
                "FULLTIME",
                LocalDate.now().plusDays(30),
                "PENDING",
                null,
                1L,
                "Công nghệ thông tin",
                new AdminTinDetailResponse.CompanyInfo(
                        5L, "Công ty Test", "https://test.vn", "Hà Nội", null, "50-100"),
                List.of(new TinKyNangResponse(7L, "Java", 2)),
                OffsetDateTime.parse("2026-12-05T01:00:00Z"),
                null,
                OffsetDateTime.parse("2026-12-04T00:00:00Z"),
                OffsetDateTime.parse("2026-12-05T00:00:00Z")
        );
    }
}
