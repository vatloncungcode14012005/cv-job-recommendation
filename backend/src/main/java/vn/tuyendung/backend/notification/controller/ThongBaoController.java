package vn.tuyendung.backend.notification.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import vn.tuyendung.backend.notification.dto.ThongBaoPageResponse;
import vn.tuyendung.backend.notification.dto.ThongBaoReadResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.notification.service.ThongBaoService;

/**
 * M36 / M-06 (QT-13, UC-14, FR-26) — mọi vai trò đã đăng nhập xem thông báo trong hệ thống của
 * mình (lọc Tất cả/Chưa đọc, số chưa đọc) và đánh dấu một thông báo đã đọc.
 */
@RestController
@RequestMapping("/api/v1/notifications")
public class ThongBaoController {

    private final ThongBaoService thongBaoService;

    public ThongBaoController(ThongBaoService thongBaoService) {
        this.thongBaoService = thongBaoService;
    }

    @GetMapping
    public ThongBaoPageResponse danhSach(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(name = "unreadOnly", defaultValue = "false") boolean unreadOnly,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return thongBaoService.list(principal.accountId(), unreadOnly, page, size);
    }

    @PutMapping("/{notifId}/read")
    public ThongBaoReadResponse danhDauDaDoc(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long notifId) {
        return thongBaoService.markRead(principal.accountId(), notifId);
    }
}
