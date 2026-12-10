package vn.tuyendung.backend.notification.controller;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.tuyendung.backend.auth.config.SecurityConfig;
import vn.tuyendung.backend.notification.dto.ThongBaoItemResponse;
import vn.tuyendung.backend.notification.dto.ThongBaoPageResponse;
import vn.tuyendung.backend.notification.dto.ThongBaoReadResponse;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.security.JwtAuthenticationFilter;
import vn.tuyendung.backend.auth.security.RestAccessDeniedHandler;
import vn.tuyendung.backend.auth.security.RestAuthenticationEntryPoint;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.notification.service.ThongBaoService;
import vn.tuyendung.backend.common.error.GlobalExceptionHandler;

@WebMvcTest(ThongBaoController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ThongBaoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TaiKhoanRepository taiKhoanRepository;

    @MockitoBean
    private ThongBaoService thongBaoService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsNotificationsOfCurrentUser() throws Exception {
        authenticateAs(VaiTroTaiKhoan.CANDIDATE);
        when(thongBaoService.list(1L, false, 0, 20)).thenReturn(pageResponse());

        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].notifId").value(5))
                .andExpect(jsonPath("$.items[0].jobId").value(100))
                .andExpect(jsonPath("$.items[0].title").value("Mời phỏng vấn"))
                .andExpect(jsonPath("$.items[0].unread").value(true))
                .andExpect(jsonPath("$.items[1].unread").value(false))
                .andExpect(jsonPath("$.unreadCount").value(1))
                .andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    void passesUnreadFilterAndPagingParameters() throws Exception {
        authenticateAs(VaiTroTaiKhoan.CANDIDATE);
        when(thongBaoService.list(1L, true, 2, 5)).thenReturn(pageResponse());

        mockMvc.perform(get("/api/v1/notifications")
                        .param("unreadOnly", "true")
                        .param("page", "2")
                        .param("size", "5")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void marksNotificationAsRead() throws Exception {
        authenticateAs(VaiTroTaiKhoan.CANDIDATE);
        when(thongBaoService.markRead(1L, 5L)).thenReturn(new ThongBaoReadResponse(
                5L, OffsetDateTime.parse("2026-12-07T10:00:00Z")));

        mockMvc.perform(put("/api/v1/notifications/5/read")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifId").value(5))
                .andExpect(jsonPath("$.readAt").exists());
    }

    @Test
    void returns404WhenNotificationIsNotOfUser() throws Exception {
        authenticateAs(VaiTroTaiKhoan.CANDIDATE);
        when(thongBaoService.markRead(anyLong(), anyLong()))
                .thenThrow(new AuthException(HttpStatus.NOT_FOUND, "NOTIF_NOT_FOUND",
                        "Không tìm thấy thông báo."));

        mockMvc.perform(put("/api/v1/notifications/5/read")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOTIF_NOT_FOUND"));
    }

    @Test
    void allowsEmployerRole() throws Exception {
        authenticateAs(VaiTroTaiKhoan.EMPLOYER);
        when(thongBaoService.list(1L, false, 0, 20)).thenReturn(pageResponse());

        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized());
    }

    private void authenticateAs(VaiTroTaiKhoan role) {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", role.name()));
        when(taiKhoanRepository.findById(1L))
                .thenReturn(Optional.of(account(role)));
    }

    private static Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("email", "user@example.com")
                .claim("role", role)
                .build();
    }

    private static TaiKhoan account(VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("user@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }

    private static ThongBaoPageResponse pageResponse() {
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-12-07T09:00:00Z");
        return new ThongBaoPageResponse(
                List.of(
                        new ThongBaoItemResponse(5L, 11L, 100L, "Mời phỏng vấn",
                                "Công ty ABC mời bạn phỏng vấn.", createdAt, null, true),
                        new ThongBaoItemResponse(4L, null, null, "Hồ sơ đã được xem",
                                "Nhà tuyển dụng đã xem hồ sơ.", createdAt, createdAt, false)),
                0, 20, 2, 1, 1);
    }

}
