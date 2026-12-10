package vn.tuyendung.backend.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;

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
import vn.tuyendung.backend.admin.dto.AdminCategoryPageResponse;
import vn.tuyendung.backend.admin.dto.AdminDanhMucCreateRequest;
import vn.tuyendung.backend.admin.dto.AdminDanhMucUpdateRequest;
import vn.tuyendung.backend.admin.dto.AdminDanhMucDetailResponse;
import vn.tuyendung.backend.admin.dto.AdminDanhMucListItemResponse;
import vn.tuyendung.backend.common.entity.LoaiDanhMuc;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.admin.service.DanhMucService;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(AdminDanhMucController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AdminDanhMucControllerTest {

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

    // ----- danh sách -----

    @Test
    void listReturns200ForAdmin() throws Exception {
        authenticateAsAdmin();
        List<AdminDanhMucListItemResponse> items = List.of(
                item(1L, LoaiDanhMuc.INDUSTRY, "Công nghệ thông tin", null, true, null,
                        OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                        OffsetDateTime.parse("2026-12-01T00:00:00Z")));
        when(danhMucService.danhSachPhanTrang(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AdminCategoryPageResponse(items, 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/admin/categories")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].categoryId").value(1))
                .andExpect(jsonPath("$.items[0].type").value("INDUSTRY"))
                .andExpect(jsonPath("$.items[0].name").value("Công nghệ thông tin"))
                .andExpect(jsonPath("$.items[0].isActive").value(true));
    }

    @Test
    void listFiltersByType() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.danhSachPhanTrang(eq(LoaiDanhMuc.INDUSTRY), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AdminCategoryPageResponse(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/admin/categories")
                        .param("type", "INDUSTRY")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void listFiltersByActive() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.danhSachPhanTrang(any(), eq(true), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AdminCategoryPageResponse(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/admin/categories")
                        .param("onlyActive", "true")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void listPassesPaging() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.danhSachPhanTrang(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AdminCategoryPageResponse(List.of(), 2, 5, 0, 0));

        mockMvc.perform(get("/api/v1/admin/categories")
                        .param("page", "2")
                        .param("size", "5")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    // ----- chi tiết -----

    @Test
    void detailReturns200ForAdmin() throws Exception {
        authenticateAsAdmin();
        AdminDanhMucDetailResponse detail = detail(1L, LoaiDanhMuc.INDUSTRY,
                "Công nghệ thông tin", null, true, null,
                OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                OffsetDateTime.parse("2026-12-01T00:00:00Z"));
        when(danhMucService.chiTiet(1L)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/admin/categories/1")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(1))
                .andExpect(jsonPath("$.type").value("INDUSTRY"))
                .andExpect(jsonPath("$.name").value("Công nghệ thông tin"))
                .andExpect(jsonPath("$.isActive").value(true));
    }

    @Test
    void detailReturns404WhenNotFound() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.chiTiet(999L))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND,
                        "DANH_MUC_NOT_FOUND", "Không tìm thấy danh mục."));

        mockMvc.perform(get("/api/v1/admin/categories/999")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_NOT_FOUND"));
    }

    // ----- tạo -----

    @Test
    void createReturns201ForAdmin() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.tao(any(AdminDanhMucCreateRequest.class)))
                .thenReturn(10L);

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Kỹ năng mới",
                                  "type": "SKILL",
                                  "isActive": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$").value(10));
    }

    @Test
    void createReturns409WhenDuplicateName() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.tao(any(AdminDanhMucCreateRequest.class)))
                .thenThrow(new AuthException(HttpStatus.CONFLICT,
                        "DANH_MUC_NAME_DUPLICATE",
                        "Tên danh mục này đã tồn tại cho loại đã chọn."));

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Trùng",
                                  "type": "SKILL"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_NAME_DUPLICATE"));
    }

    @Test
    void createReturns400WhenNameBlank() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.tao(any(AdminDanhMucCreateRequest.class)))
                .thenThrow(new AuthException(HttpStatus.BAD_REQUEST,
                        "AUTH_VALIDATION_ERROR", "Vui lòng nhập tên danh mục."));

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "   ",
                                  "type": "SKILL"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_VALIDATION_ERROR"));
    }

    @Test
    void createReturns400WhenTypeInvalid() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.tao(any(AdminDanhMucCreateRequest.class)))
                .thenThrow(new AuthException(HttpStatus.BAD_REQUEST,
                        "DANH_MUC_TYPE_INVALID",
                        "Loại danh mục không hợp lệ (chỉ chấp nhận INDUSTRY hoặc SKILL)."));

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_TYPE_INVALID"));
    }

    @Test
    void createReturns400WhenParentNotFound() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.tao(any(AdminDanhMucCreateRequest.class)))
                .thenThrow(new AuthException(HttpStatus.BAD_REQUEST,
                        "DANH_MUC_PARENT_NOT_FOUND",
                        "Danh mục cha không tồn tại."));

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Con",
                                  "type": "SKILL",
                                  "parentId": 999
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_PARENT_NOT_FOUND"));
    }

    @Test
    void createReturns400WhenParentTypeMismatch() throws Exception {
        authenticateAsAdmin();
        when(danhMucService.tao(any(AdminDanhMucCreateRequest.class)))
                .thenThrow(new AuthException(HttpStatus.BAD_REQUEST,
                        "DANH_MUC_PARENT_TYPE_MISMATCH",
                        "Danh mục cha phải cùng loại với danh mục con."));

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Con",
                                  "type": "SKILL",
                                  "parentId": 1
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_PARENT_TYPE_MISMATCH"));
    }

    // ----- cập nhật -----

    @Test
    void updateReturns200ForAdmin() throws Exception {
        authenticateAsAdmin();

        mockMvc.perform(put("/api/v1/admin/categories/1")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Công nghệ thông tin Mới"
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void updateReturns404WhenNotFound() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.NOT_FOUND,
                        "DANH_MUC_NOT_FOUND", "Không tìm thấy danh mục."))
                .when(danhMucService).capNhat(eq(999L), any(AdminDanhMucUpdateRequest.class));

        mockMvc.perform(put("/api/v1/admin/categories/999")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Tên mới"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_NOT_FOUND"));
    }

    @Test
    void updateReturns409WhenDuplicateName() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.CONFLICT,
                        "DANH_MUC_NAME_DUPLICATE",
                        "Tên danh mục này đã tồn tại cho loại đã chọn."))
                .when(danhMucService).capNhat(eq(1L), any(AdminDanhMucUpdateRequest.class));

        mockMvc.perform(put("/api/v1/admin/categories/1")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Trùng"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_NAME_DUPLICATE"));
    }

    @Test
    void updateReturns400WhenParentNotFound() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.BAD_REQUEST,
                        "DANH_MUC_PARENT_NOT_FOUND",
                        "Danh mục cha không tồn tại."))
                .when(danhMucService).capNhat(eq(1L), any(AdminDanhMucUpdateRequest.class));

        mockMvc.perform(put("/api/v1/admin/categories/1")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": 999
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_PARENT_NOT_FOUND"));
    }

    @Test
    void updateReturns400WhenParentSelf() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.BAD_REQUEST,
                        "AUTH_INVALID_REQUEST",
                        "Danh mục không thể là cha của chính nó."))
                .when(danhMucService).capNhat(eq(1L), any(AdminDanhMucUpdateRequest.class));

        mockMvc.perform(put("/api/v1/admin/categories/1")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": 1
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH_INVALID_REQUEST"));
    }

    @Test
    void updateReturns400WhenParentTypeMismatch() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.BAD_REQUEST,
                        "DANH_MUC_PARENT_TYPE_MISMATCH",
                        "Danh mục cha phải cùng loại với danh mục con."))
                .when(danhMucService).capNhat(eq(1L), any(AdminDanhMucUpdateRequest.class));

        mockMvc.perform(put("/api/v1/admin/categories/1")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "SKILL",
                                  "parentId": 1
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_PARENT_TYPE_MISMATCH"));
    }

    // ----- xóa -----

    @Test
    void deleteReturns204ForAdmin() throws Exception {
        authenticateAsAdmin();

        mockMvc.perform(delete("/api/v1/admin/categories/1")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteReturns404WhenNotFound() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.NOT_FOUND,
                        "DANH_MUC_NOT_FOUND", "Không tìm thấy danh mục."))
                .when(danhMucService).xoa(999L);

        mockMvc.perform(delete("/api/v1/admin/categories/999")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_NOT_FOUND"));
    }

    @Test
    void deleteReturns409WhenHasChildren() throws Exception {
        authenticateAsAdmin();
        doThrow(new AuthException(HttpStatus.CONFLICT,
                        "DANH_MUC_HAS_CHILDREN",
                        "Danh mục có con, không thể xóa."))
                .when(danhMucService).xoa(1L);

        mockMvc.perform(delete("/api/v1/admin/categories/1")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DANH_MUC_HAS_CHILDREN"));
    }

    // ----- phân quyền -----

    @Test
    void employerCannotReachAdminDanhMucApi() throws Exception {
        authenticateAs(VaiTroTaiKhoan.EMPLOYER);

        mockMvc.perform(get("/api/v1/admin/categories")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void candidateCannotReachAdminDanhMucApi() throws Exception {
        authenticateAs(VaiTroTaiKhoan.CANDIDATE);

        mockMvc.perform(get("/api/v1/admin/categories/1")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
    }

    @Test
    void missingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_UNAUTHORIZED"));
    }

    // ----- trợ giúp -----

    private void authenticateAsAdmin() {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt(VaiTroTaiKhoan.ADMIN));
        when(taiKhoanRepository.findById(1L)).thenReturn(java.util.Optional.of(account(VaiTroTaiKhoan.ADMIN)));
    }

    private void authenticateAs(VaiTroTaiKhoan role) {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt(role));
        when(taiKhoanRepository.findById(1L)).thenReturn(java.util.Optional.of(account(role)));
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

    private static AdminDanhMucListItemResponse item(Long categoryId,
                                                     LoaiDanhMuc type,
                                                     String name,
                                                     Long parentId,
                                                     boolean isActive,
                                                     List<String> aliases,
                                                     OffsetDateTime createdAt,
                                                     OffsetDateTime updatedAt) {
        return new AdminDanhMucListItemResponse(categoryId, type, name, parentId, isActive, aliases, createdAt, updatedAt);
    }

    private static AdminDanhMucDetailResponse detail(Long categoryId,
                                                      LoaiDanhMuc type,
                                                      String name,
                                                      Long parentId,
                                                      boolean isActive,
                                                      List<String> aliases,
                                                      OffsetDateTime createdAt,
                                                      OffsetDateTime updatedAt) {
        return new AdminDanhMucDetailResponse(categoryId, type, name, parentId, isActive, aliases, createdAt, updatedAt);
    }
}
