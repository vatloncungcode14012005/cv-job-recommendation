package vn.tuyendung.backend.job.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.admin.dto.AdminDanhMucListItemResponse;
import vn.tuyendung.backend.common.entity.LoaiDanhMuc;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.admin.service.DanhMucService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PublicCategoryController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class PublicCategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private DanhMucService danhMucService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void guestCanFetchActiveCategoriesByType() throws Exception {
        when(danhMucService.danhSachCongKhai(LoaiDanhMuc.SKILL)).thenReturn(List.of(
                new AdminDanhMucListItemResponse(
                        10L, LoaiDanhMuc.SKILL, "Java", null, true, List.of("Java SE"),
                        OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                        OffsetDateTime.parse("2026-12-01T00:00:00Z"))));

        mockMvc.perform(get("/api/v1/categories").param("type", "SKILL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryId").value(10))
                .andExpect(jsonPath("$[0].type").value("SKILL"))
                .andExpect(jsonPath("$[0].name").value("Java"));
    }
}

