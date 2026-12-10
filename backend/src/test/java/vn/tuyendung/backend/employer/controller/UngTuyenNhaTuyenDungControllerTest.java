package vn.tuyendung.backend.employer.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.employer.dto.CapNhatTrangThaiUngTuyenRequest;
import vn.tuyendung.backend.employer.dto.CapNhatTrangThaiUngTuyenResponse;
import vn.tuyendung.backend.candidate.dto.SkillResponse;
import vn.tuyendung.backend.employer.dto.UngVienHoSoChiTietResponse;
import vn.tuyendung.backend.employer.dto.UngVienUngTuyenListItemResponse;
import vn.tuyendung.backend.employer.dto.UngVienUngTuyenPageResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.employer.service.UngTuyenNhaTuyenDungService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(UngTuyenNhaTuyenDungController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class UngTuyenNhaTuyenDungControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private UngTuyenNhaTuyenDungService ungTuyenNhaTuyenDungService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsApplicationsOfOwnJob() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.list(1L, 100L, 0, 20)).thenReturn(pageResponse());

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].applicationId").value(11))
                .andExpect(jsonPath("$.items[0].fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.items[0].desiredPosition").value("Backend Developer"))
                .andExpect(jsonPath("$.items[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$.items[0].matchScore").value(92.5))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void passesPagingParametersToService() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.list(1L, 100L, 2, 5)).thenReturn(pageResponse());

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications")
                        .param("page", "2")
                        .param("size", "5")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void returnsApplicationDetailWithCandidateAndCv() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.detail(1L, 100L, 11L)).thenReturn(detailResponse());

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications/11")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(11))
                .andExpect(jsonPath("$.status").value("VIEWED"))
                .andExpect(jsonPath("$.candidate.fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.candidate.email").value("candidate@example.com"))
                .andExpect(jsonPath("$.cv.cvId").value(30))
                .andExpect(jsonPath("$.cv.fileName").value("cv-nguyen-van-a.docx"))
                .andExpect(jsonPath("$.matchScore").value(92.5))
                .andExpect(jsonPath("$.matchedSkills[0]").value("Java"))
                .andExpect(jsonPath("$.skills[0].name").value("Java"))
                .andExpect(jsonPath("$.cv.fileAvailable").value(true));
    }

    @Test
    void returns404WhenApplicationIsNotInJob() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.detail(1L, 100L, 11L))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "UNG_TUYEN_NOT_FOUND",
                        "Không tìm thấy hồ sơ ứng tuyển."));

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications/11")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("UNG_TUYEN_NOT_FOUND"));
    }

    @Test
    void downloadsCvOfApplication() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.cvFile(1L, 100L, 11L)).thenReturn(
                new UngTuyenNhaTuyenDungService.CvFile(
                        new byte[] {0x25, 0x50, 0x44, 0x46}, "cv-nguyen-van-a.pdf", "application/pdf"));

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications/11/cv")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("cv-nguyen-van-a.pdf")))
                .andExpect(content().bytes(new byte[] {0x25, 0x50, 0x44, 0x46}));
    }

    @Test
    void returns404WhenCvIsMissing() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.cvFile(anyLong(), anyLong(), anyLong()))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND",
                        "Hồ sơ ứng tuyển không có tệp CV."));

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications/11/cv")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("CV_NOT_FOUND"));
    }

    @Test
    void rejectsCandidateRoleForDetail() throws Exception {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L))
                .thenReturn(Optional.of(account(VaiTroTaiKhoan.CANDIDATE)));

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications/11")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void requiresAuthenticationForDetail() throws Exception {
        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications/11"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returns404WhenJobIsNotOfEmployer() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.list(1L, 100L, 0, 20))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TIN_NOT_FOUND"));
    }

    @Test
    void returns409WhenCompanyProfileMissing() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.list(anyLong(), anyLong(), anyInt(), anyInt()))
                .thenThrow(new AuthException(HttpStatus.CONFLICT, "TIN_COMPANY_REQUIRED",
                        "Vui lòng hoàn thiện hồ sơ công ty trước khi xử lý hồ sơ ứng tuyển."));

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("TIN_COMPANY_REQUIRED"));
    }

    @Test
    void rejectsCandidateRole() throws Exception {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L))
                .thenReturn(Optional.of(account(VaiTroTaiKhoan.CANDIDATE)));

        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/employers/me/jobs/100/applications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updatesStatusWithNote() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.updateStatus(eq(1L), eq(100L), eq(11L),
                eq(new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.INTERVIEW, "Hẹn 9h"))))
                .thenReturn(new CapNhatTrangThaiUngTuyenResponse(
                        11L, TrangThaiUngTuyen.INTERVIEW, "Hẹn 9h",
                        OffsetDateTime.parse("2026-12-07T09:00:00Z")));

        mockMvc.perform(put("/api/v1/employers/me/jobs/100/applications/11/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INTERVIEW\",\"note\":\"Hẹn 9h\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(11))
                .andExpect(jsonPath("$.status").value("INTERVIEW"))
                .andExpect(jsonPath("$.note").value("Hẹn 9h"))
                .andExpect(jsonPath("$.updatedAt").exists());
    }

    @Test
    void marksApplicationAsViewed() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.markViewed(1L, 100L, 11L))
                .thenReturn(new CapNhatTrangThaiUngTuyenResponse(
                        11L, TrangThaiUngTuyen.VIEWED, null,
                        OffsetDateTime.parse("2026-12-07T09:00:00Z")));

        mockMvc.perform(put("/api/v1/employers/me/jobs/100/applications/11/viewed")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(11))
                .andExpect(jsonPath("$.status").value("VIEWED"));
    }

    @Test
    void returns409ForInvalidTransition() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.updateStatus(anyLong(), anyLong(), anyLong(), any()))
                .thenThrow(new AuthException(HttpStatus.CONFLICT, "UNG_TUYEN_INVALID_STATUS",
                        "Không thể chuyển sang trạng thái này."));

        mockMvc.perform(put("/api/v1/employers/me/jobs/100/applications/11/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("UNG_TUYEN_INVALID_STATUS"));
    }

    @Test
    void returns404WhenApplicationIsMissingOnStatusUpdate() throws Exception {
        authenticateAsEmployer();
        when(ungTuyenNhaTuyenDungService.updateStatus(anyLong(), anyLong(), anyLong(), any()))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "UNG_TUYEN_NOT_FOUND",
                        "Không tìm thấy hồ sơ ứng tuyển."));

        mockMvc.perform(put("/api/v1/employers/me/jobs/100/applications/11/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"VIEWED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("UNG_TUYEN_NOT_FOUND"));
    }

    @Test
    void returns400WhenStatusIsMissing() throws Exception {
        authenticateAsEmployer();

        mockMvc.perform(put("/api/v1/employers/me/jobs/100/applications/11/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Chỉ có ghi chú\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.message").value("Vui lòng chọn trạng thái mới."));
    }

    @Test
    void returns400ForUnknownStatusValue() throws Exception {
        authenticateAsEmployer();

        mockMvc.perform(put("/api/v1/employers/me/jobs/100/applications/11/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PASSED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_INVALID_REQUEST"));
    }

    @Test
    void rejectsCandidateRoleForStatusUpdate() throws Exception {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L))
                .thenReturn(Optional.of(account(VaiTroTaiKhoan.CANDIDATE)));

        mockMvc.perform(put("/api/v1/employers/me/jobs/100/applications/11/status")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"VIEWED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void requiresAuthenticationForStatusUpdate() throws Exception {
        mockMvc.perform(put("/api/v1/employers/me/jobs/100/applications/11/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"VIEWED\"}"))
                .andExpect(status().isUnauthorized());
    }

    private void authenticateAsEmployer() {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "EMPLOYER"));
        when(taiKhoanRepository.findById(1L))
                .thenReturn(Optional.of(account(VaiTroTaiKhoan.EMPLOYER)));
    }

    private static Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("email", "employer@example.com")
                .claim("role", role)
                .build();
    }

    private static TaiKhoan account(VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("employer@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }

    private static UngVienHoSoChiTietResponse detailResponse() {
        return new UngVienHoSoChiTietResponse(
                11L,
                100L,
                TrangThaiUngTuyen.VIEWED,
                OffsetDateTime.parse("2026-12-07T08:00:00Z"),
                new BigDecimal("92.50"),
                List.of("Java"),
                List.of("Docker"),
                "Em rất mong muốn vị trí này.",
                null,
                new UngVienHoSoChiTietResponse.CandidateInfo(
                        7L, "Nguyễn Văn A", "candidate@example.com", "0900000000",
                        "Hà Nội", "Backend Developer", 15_000_000L, 25_000_000L, "FULLTIME"),
                new UngVienHoSoChiTietResponse.CvInfo(
                        30L, "cv-nguyen-van-a.docx", "DOCX", 128,
                        OffsetDateTime.parse("2026-12-06T08:00:00Z"), "DONE", true),
                List.of(new SkillResponse(50L, "Java", 3, null)),
                List.of(),
                List.of());
    }

    private static UngVienUngTuyenPageResponse pageResponse() {
        return new UngVienUngTuyenPageResponse(
                List.of(new UngVienUngTuyenListItemResponse(
                        11L,
                        7L,
                        "Nguyễn Văn A",
                        "Backend Developer",
                        TrangThaiUngTuyen.SUBMITTED,
                        OffsetDateTime.parse("2026-12-07T08:00:00Z"),
                        new BigDecimal("92.50"))),
                0,
                20,
                1,
                1);
    }
}
