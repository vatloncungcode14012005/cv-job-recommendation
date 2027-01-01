package vn.tuyendung.backend.job.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import vn.tuyendung.backend.job.dto.TinKyNangResponse;
import vn.tuyendung.backend.job.dto.TinTuyenDungListItemResponse;
import vn.tuyendung.backend.job.dto.TinTuyenDungPageResponse;
import vn.tuyendung.backend.job.dto.TinTuyenDungRequest;
import vn.tuyendung.backend.job.dto.TinTuyenDungResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.job.service.TinTuyenDungService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(TinTuyenDungController.class)
@Import({
                SecurityConfig.class,
                JwtAuthenticationFilter.class,
                RestAuthenticationEntryPoint.class,
                RestAccessDeniedHandler.class,
                GlobalExceptionHandler.class
})
class TinTuyenDungControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private JwtService jwtService;

        @MockitoBean
        private TaiKhoanRepository taiKhoanRepository;

        @MockitoBean
        private TinTuyenDungService tinTuyenDungService;

        @AfterEach
        void clearContext() {
                SecurityContextHolder.clearContext();
        }

        @Test
        void postReturns201WhenCreatingDraft() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.create(eq(1L), any(TinTuyenDungRequest.class)))
                                .thenReturn(response(100L, "DRAFT"));

                mockMvc.perform(post("/api/v1/employers/me/jobs")
                                .header("Authorization", "Bearer token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "title": "Lập trình viên Java",
                                                  "description": "Mô tả công việc",
                                                  "requiredSkills": "Có kinh nghiệm Java, Spring Boot",
                                                  "location": "Hà Nội",
                                                  "workType": "FULLTIME",
                                                  "industryId": 1,
                                                  "skills": [{"categoryId": 7, "weight": 2}]
                                                }
                                                """))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.jobId").value(100))
                                .andExpect(jsonPath("$.status").value("DRAFT"))
                                .andExpect(jsonPath("$.companyId").value(5))
                                .andExpect(jsonPath("$.skills[0].categoryId").value(7));
        }

        @Test
        void postReturns400WhenTitleBlank() throws Exception {
                authenticateAsEmployer();

                mockMvc.perform(post("/api/v1/employers/me/jobs")
                                .header("Authorization", "Bearer token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "title": "   ",
                                                  "description": "Mô tả",
                                                  "requiredSkills": "Có kinh nghiệm Java",
                                                  "location": "Hà Nội",
                                                  "workType": "FULLTIME",
                                                  "industryId": 1
                                                }
                                                """))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.error.message")
                                                .value("Vui lòng nhập chức danh tin tuyển dụng."));
        }

        @Test
        void postReturns400WhenRequiredSkillsBlank() throws Exception {
                authenticateAsEmployer();

                mockMvc.perform(post("/api/v1/employers/me/jobs")
                                .header("Authorization", "Bearer token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "title": "Lập trình viên Java",
                                                  "description": "Mô tả",
                                                  "requiredSkills": "   ",
                                                  "location": "Hà Nội",
                                                  "workType": "FULLTIME",
                                                  "industryId": 1
                                                }
                                                """))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.error.message")
                                                .value("Vui lòng nhập yêu cầu ứng viên."));
        }

        @Test
        void postReturns409WhenCompanyProfileMissing() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.create(eq(1L), any(TinTuyenDungRequest.class)))
                                .thenThrow(new AuthException(HttpStatus.CONFLICT, "TIN_COMPANY_REQUIRED",
                                                "Vui lòng hoàn thiện hồ sơ công ty trước khi đăng tin."));

                mockMvc.perform(post("/api/v1/employers/me/jobs")
                                .header("Authorization", "Bearer token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "title": "Lập trình viên Java",
                                                  "description": "Mô tả",
                                                  "requiredSkills": "Java, PostgreSQL",
                                                  "location": "Hà Nội",
                                                  "workType": "FULLTIME",
                                                  "industryId": 1
                                                }
                                                """))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.error.code").value("TIN_COMPANY_REQUIRED"));
        }

        @Test
        void putReturns200WhenUpdatingDraft() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.update(eq(1L), eq(100L), any(TinTuyenDungRequest.class)))
                                .thenReturn(response(100L, "DRAFT"));

                mockMvc.perform(put("/api/v1/employers/me/jobs/100")
                                .header("Authorization", "Bearer token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "title": "Lập trình viên Java",
                                                  "description": "Mô tả mới",
                                                  "requiredSkills": "Java, Spring Boot",
                                                  "location": "Hà Nội",
                                                  "workType": "FULLTIME",
                                                  "industryId": 1
                                                }
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.jobId").value(100))
                                .andExpect(jsonPath("$.status").value("DRAFT"));
        }

        @Test
        void putReturns409WhenJobNotDraft() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.update(eq(1L), eq(100L), any(TinTuyenDungRequest.class)))
                                .thenThrow(new AuthException(HttpStatus.CONFLICT, "TIN_NOT_EDITABLE",
                                                "Chỉ sửa được tin ở trạng thái nháp."));

                mockMvc.perform(put("/api/v1/employers/me/jobs/100")
                                .header("Authorization", "Bearer token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "title": "Lập trình viên Java",
                                                  "description": "Mô tả",
                                                  "requiredSkills": "Java, Spring Boot",
                                                  "location": "Hà Nội",
                                                  "workType": "FULLTIME",
                                                  "industryId": 1
                                                }
                                                """))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.error.code").value("TIN_NOT_EDITABLE"));
        }

        @Test
        void getListReturns200WithStatusAndApplicationCounts() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.list(1L, "APPROVED", 0, 20)).thenReturn(pageResponse());

                mockMvc.perform(get("/api/v1/employers/me/jobs")
                                .param("status", "APPROVED")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.items[0].jobId").value(100))
                                .andExpect(jsonPath("$.items[0].status").value("APPROVED"))
                                .andExpect(jsonPath("$.items[0].applicationCount").value(4))
                                .andExpect(jsonPath("$.totalItems").value(1))
                                .andExpect(jsonPath("$.totalPages").value(1));
        }

        @Test
        void getListReturns400WhenStatusInvalid() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.list(1L, "KHONG_CO", 0, 20))
                                .thenThrow(new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_STATUS",
                                                "Trạng thái tin không hợp lệ: KHONG_CO"));

                mockMvc.perform(get("/api/v1/employers/me/jobs")
                                .param("status", "KHONG_CO")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.error.code").value("TIN_INVALID_STATUS"));
        }

        @Test
        void getReturns200WhenOwnJob() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.get(1L, 100L)).thenReturn(response(100L, "DRAFT"));

                mockMvc.perform(get("/api/v1/employers/me/jobs/100")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.jobId").value(100))
                                .andExpect(jsonPath("$.title").value("Lập trình viên Java"));
        }

        @Test
        void getReturns404WhenJobNotFound() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.get(1L, 100L))
                                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                                                "Không tìm thấy tin tuyển dụng."));

                mockMvc.perform(get("/api/v1/employers/me/jobs/100")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.error.code").value("TIN_NOT_FOUND"));
        }

        @Test
        void deleteReturns204WhenDraft() throws Exception {
                authenticateAsEmployer();

                mockMvc.perform(delete("/api/v1/employers/me/jobs/100")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isNoContent());
        }

        @Test
        void deleteReturns409WhenJobNotDraft() throws Exception {
                authenticateAsEmployer();
                doThrow(new AuthException(HttpStatus.CONFLICT, "TIN_NOT_EDITABLE",
                                "Chỉ xoá được tin ở trạng thái nháp."))
                                .when(tinTuyenDungService).delete(1L, 100L);

                mockMvc.perform(delete("/api/v1/employers/me/jobs/100")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.error.code").value("TIN_NOT_EDITABLE"));
        }

        @Test
        void submitReturns200WhenJobIsDraft() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.submit(1L, 100L)).thenReturn(response(100L, "PENDING"));

                mockMvc.perform(post("/api/v1/employers/me/jobs/100/submit")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.jobId").value(100))
                                .andExpect(jsonPath("$.status").value("PENDING"));
        }

        @Test
        void submitReturns400WhenNoSkill() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.submit(1L, 100L))
                                .thenThrow(new AuthException(HttpStatus.BAD_REQUEST, "TIN_SKILL_REQUIRED",
                                                "Vui lòng nhập chức danh, mô tả và ít nhất một yêu cầu kỹ năng."));

                mockMvc.perform(post("/api/v1/employers/me/jobs/100/submit")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.error.code").value("TIN_SKILL_REQUIRED"));
        }

        @Test
        void submitReturns409WhenJobNotSubmittable() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.submit(1L, 100L))
                                .thenThrow(new AuthException(HttpStatus.CONFLICT, "TIN_NOT_SUBMITTABLE",
                                                "Chỉ gửi duyệt được tin ở trạng thái nháp hoặc bị từ chối."));

                mockMvc.perform(post("/api/v1/employers/me/jobs/100/submit")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.error.code").value("TIN_NOT_SUBMITTABLE"));
        }

        @Test
        void submitReturns404WhenJobNotFound() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.submit(1L, 100L))
                                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                                                "Không tìm thấy tin tuyển dụng."));

                mockMvc.perform(post("/api/v1/employers/me/jobs/100/submit")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.error.code").value("TIN_NOT_FOUND"));
        }

        @Test
        void closeReturns200WhenJobApproved() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.close(1L, 100L)).thenReturn(response(100L, "CLOSED"));

                mockMvc.perform(post("/api/v1/employers/me/jobs/100/close")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("CLOSED"));
        }

        @Test
        void closeReturns409WhenJobNotApproved() throws Exception {
                authenticateAsEmployer();
                when(tinTuyenDungService.close(1L, 100L))
                                .thenThrow(new AuthException(HttpStatus.CONFLICT, "TIN_NOT_CLOSABLE",
                                                "Chỉ đóng được tin đã duyệt."));

                mockMvc.perform(post("/api/v1/employers/me/jobs/100/close")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.error.code").value("TIN_NOT_CLOSABLE"));
        }

        @Test
        void candidateCannotReachEmployerJobsApi() throws Exception {
                when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
                when(taiKhoanRepository.findById(1L))
                                .thenReturn(Optional.of(account(VaiTroTaiKhoan.CANDIDATE)));

                mockMvc.perform(get("/api/v1/employers/me/jobs/100")
                                .header("Authorization", "Bearer token"))
                                .andExpect(status().isForbidden())
                                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
        }

        @Test
        void missingTokenReturns401() throws Exception {
                mockMvc.perform(post("/api/v1/employers/me/jobs")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"title\":\"Tin\"}"))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.error.code").value("AUTH_UNAUTHORIZED"));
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

        private static TinTuyenDungPageResponse pageResponse() {
                return new TinTuyenDungPageResponse(
                                List.of(new TinTuyenDungListItemResponse(
                                                100L,
                                                "Lập trình viên Java",
                                                "APPROVED",
                                                "Hà Nội",
                                                "FULLTIME",
                                                new BigDecimal("1500"),
                                                new BigDecimal("2500"),
                                                LocalDate.now().plusDays(30),
                                                4L,
                                                null,
                                                OffsetDateTime.parse("2026-12-06T00:00:00Z"),
                                                OffsetDateTime.parse("2026-12-06T00:00:00Z"),
                                                OffsetDateTime.parse("2026-12-06T00:00:00Z"),
                                                OffsetDateTime.parse("2026-12-06T00:00:00Z"))),
                                0,
                                20,
                                1,
                                1);
        }

    private static TinTuyenDungResponse response(Long jobId, String status) {
        return new TinTuyenDungResponse(
                jobId,
                5L,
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
                status,
                null,
                1L,
                List.of(new TinKyNangResponse(7L, "Java", 2)),
                OffsetDateTime.parse("2026-12-06T00:00:00Z"),
                OffsetDateTime.parse("2026-12-06T00:00:00Z")
        );
    }
}
