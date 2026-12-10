package vn.tuyendung.backend.candidate.controller;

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
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.candidate.service.CvFileService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CvFileController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class CvFileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private CvFileService cvFileService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void candidateOwnerDownloadsPdfFile() throws Exception {
        authenticateAs(1L, VaiTroTaiKhoan.CANDIDATE);
        when(cvFileService.loadFile(1L, VaiTroTaiKhoan.CANDIDATE, 10L))
                .thenReturn(new CvFileService.CvFileData(
                        new byte[] {0x25, 0x50, 0x44, 0x46}, "my-cv.pdf", "application/pdf"));

        mockMvc.perform(get("/api/v1/cvs/10/file")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("my-cv.pdf")))
                .andExpect(content().bytes(new byte[] {0x25, 0x50, 0x44, 0x46}));
    }

    @Test
    void employerAuthorizedByBr05DownloadsDocxFile() throws Exception {
        authenticateAs(2L, VaiTroTaiKhoan.EMPLOYER);
        String docxType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        when(cvFileService.loadFile(2L, VaiTroTaiKhoan.EMPLOYER, 10L))
                .thenReturn(new CvFileService.CvFileData(new byte[] {0x50, 0x4B}, "cv.docx", docxType));

        mockMvc.perform(get("/api/v1/cvs/10/file")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(docxType))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("cv.docx")));
    }

    @Test
    void returns403WhenEmployerUnauthorized() throws Exception {
        authenticateAs(2L, VaiTroTaiKhoan.EMPLOYER);
        when(cvFileService.loadFile(2L, VaiTroTaiKhoan.EMPLOYER, 10L))
                .thenThrow(new AuthException(HttpStatus.FORBIDDEN, "PROFILE_HIDDEN",
                        "Ứng viên không chia sẻ hồ sơ."));

        mockMvc.perform(get("/api/v1/cvs/10/file")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PROFILE_HIDDEN"));
    }

    @Test
    void returns404WithMsg13WhenPurged() throws Exception {
        authenticateAs(2L, VaiTroTaiKhoan.EMPLOYER);
        when(cvFileService.loadFile(2L, VaiTroTaiKhoan.EMPLOYER, 10L))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "CV_FILE_PURGED",
                        "Ứng viên đã xóa tệp CV này. Hồ sơ ứng tuyển và dữ liệu trích xuất vẫn được giữ."));

        mockMvc.perform(get("/api/v1/cvs/10/file")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("CV_FILE_PURGED"));
    }

    @Test
    void adminCannotAccessCvFileEndpoint() throws Exception {
        authenticateAs(9L, VaiTroTaiKhoan.ADMIN);

        mockMvc.perform(get("/api/v1/cvs/10/file")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    private void authenticateAs(Long id, VaiTroTaiKhoan role) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(String.valueOf(id))
                .claim("email", "user@example.com")
                .claim("role", role.name())
                .build();
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(id);
        account.setEmail("user@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        when(jwtService.parseAccessToken("token")).thenReturn(jwt);
        when(taiKhoanRepository.findById(id)).thenReturn(Optional.of(account));
    }
}

