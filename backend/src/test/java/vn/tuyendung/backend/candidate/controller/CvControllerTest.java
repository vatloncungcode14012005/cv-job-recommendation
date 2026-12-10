package vn.tuyendung.backend.candidate.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.candidate.dto.CvExtractionResponse;
import vn.tuyendung.backend.candidate.dto.CvResponse;
import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiTrichXuat;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.candidate.service.CvService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CvController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class CvControllerTest {

    private static final byte[] PDF_BYTES = "%PDF-1.4\ncv".getBytes(StandardCharsets.UTF_8);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private CvService cvService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @BeforeEach
    void setUpCandidateAuth() {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(1L, VaiTroTaiKhoan.CANDIDATE)));
    }

    @Test
    void uploadCvReturns201() throws Exception {
        when(cvService.upload(any(TaiKhoan.class), any())).thenReturn(new CvResponse(
                10L, "cv.pdf", LoaiTepCv.PDF, 1, true, TrangThaiTrichXuat.PENDING, OffsetDateTime.now()));

        mockMvc.perform(multipart("/api/v1/candidates/me/cvs/upload")
                        .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", PDF_BYTES))
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cvId").value(10))
                .andExpect(jsonPath("$.fileType").value("PDF"))
                .andExpect(jsonPath("$.isPrimary").value(true))
                .andExpect(jsonPath("$.extractionStatus").value("PENDING"));
    }

    @Test
    void uploadCvReturns400WhenPartMissing() throws Exception {
        mockMvc.perform(multipart("/api/v1/candidates/me/cvs/upload")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("CV_EMPTY_FILE"));
    }

    @Test
    void uploadCvReturns400WhenFileInvalid() throws Exception {
        when(cvService.upload(any(TaiKhoan.class), any())).thenThrow(new AuthException(
                HttpStatus.BAD_REQUEST, "CV_INVALID_FILE_TYPE",
                "Chỉ nhận tệp PDF hoặc DOCX, dung lượng tối đa 5 MB."));

        mockMvc.perform(multipart("/api/v1/candidates/me/cvs/upload")
                        .file(new MockMultipartFile("file", "cv.png", "image/png", PDF_BYTES))
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("CV_INVALID_FILE_TYPE"));
    }

    @Test
    void uploadCvReturns403ForEmployer() throws Exception {
        when(jwtService.parseAccessToken("employer-token")).thenReturn(jwt("2", "EMPLOYER"));
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account(2L, VaiTroTaiKhoan.EMPLOYER)));

        mockMvc.perform(multipart("/api/v1/candidates/me/cvs/upload")
                        .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", PDF_BYTES))
                        .header("Authorization", "Bearer employer-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void listCvReturns200WithPrimaryFirst() throws Exception {
        when(cvService.list(any(TaiKhoan.class))).thenReturn(List.of(
                new CvResponse(10L, "a.pdf", LoaiTepCv.PDF, 1, true, TrangThaiTrichXuat.PENDING, OffsetDateTime.now()),
                new CvResponse(11L, "b.pdf", LoaiTepCv.PDF, 2, false, TrangThaiTrichXuat.PENDING, OffsetDateTime.now())));

        mockMvc.perform(get("/api/v1/candidates/me/cvs")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].cvId").value(10))
                .andExpect(jsonPath("$[0].isPrimary").value(true))
                .andExpect(jsonPath("$[1].isPrimary").value(false));
    }

    @Test
    void getExtractionReturns200WhenDone() throws Exception {
        when(cvService.getExtraction(any(TaiKhoan.class), eq(10L))).thenReturn(
                new CvExtractionResponse(
                        10L,
                        TrangThaiTrichXuat.DONE,
                        "Nguyen Van A",
                        null,
                        null,
                        "Backend Developer",
                        List.of(),
                        List.of(),
                        List.of(),
                        OffsetDateTime.now()));

        mockMvc.perform(get("/api/v1/candidates/me/cvs/10/extraction")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cvId").value(10))
                .andExpect(jsonPath("$.extractionStatus").value("DONE"))
                .andExpect(jsonPath("$.extractedText").value("Nguyen Van A"))
                .andExpect(jsonPath("$.desiredPosition").value("Backend Developer"));
    }

    @Test
    void getExtractionReturns404WhenNotFound() throws Exception {
        when(cvService.getExtraction(any(TaiKhoan.class), eq(99L))).thenThrow(
                new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND", "Không tìm thấy CV."));

        mockMvc.perform(get("/api/v1/candidates/me/cvs/99/extraction")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("CV_NOT_FOUND"));
    }

    @Test
    void getExtractionReturns403ForEmployer() throws Exception {
        when(jwtService.parseAccessToken("employer-token")).thenReturn(jwt("2", "EMPLOYER"));
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account(2L, VaiTroTaiKhoan.EMPLOYER)));

        mockMvc.perform(get("/api/v1/candidates/me/cvs/10/extraction")
                        .header("Authorization", "Bearer employer-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void deleteCvReturns204() throws Exception {
        mockMvc.perform(delete("/api/v1/candidates/me/cvs/10")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNoContent());

        verify(cvService).delete(any(TaiKhoan.class), eq(10L));
    }

    @Test
    void deleteCvReturns404WhenNotFound() throws Exception {
        doThrow(new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND", "Không tìm thấy CV."))
                .when(cvService).delete(any(TaiKhoan.class), eq(99L));

        mockMvc.perform(delete("/api/v1/candidates/me/cvs/99")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("CV_NOT_FOUND"));
    }

    @Test
    void setPrimaryCvReturns200() throws Exception {
        when(cvService.setPrimary(any(TaiKhoan.class), eq(11L))).thenReturn(
                new CvResponse(11L, "b.pdf", LoaiTepCv.PDF, 2, true, TrangThaiTrichXuat.PENDING, OffsetDateTime.now()));

        mockMvc.perform(put("/api/v1/candidates/me/cvs/11/primary")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cvId").value(11))
                .andExpect(jsonPath("$.isPrimary").value(true));
    }

    @Test
    void setPrimaryCvReturns403ForEmployer() throws Exception {
        when(jwtService.parseAccessToken("employer-token")).thenReturn(jwt("2", "EMPLOYER"));
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account(2L, VaiTroTaiKhoan.EMPLOYER)));

        mockMvc.perform(put("/api/v1/candidates/me/cvs/11/primary")
                        .header("Authorization", "Bearer employer-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    private static Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("email", "user@example.com")
                .claim("role", role)
                .build();
    }

    private TaiKhoan account(Long id, VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(id);
        account.setEmail("user@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }
}
