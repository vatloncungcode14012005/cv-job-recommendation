package vn.tuyendung.backend.auth.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.auth.dto.AdminTaiKhoanDetailResponse;
import vn.tuyendung.backend.auth.dto.AdminTaiKhoanListItemResponse;
import vn.tuyendung.backend.auth.dto.AdminTaiKhoanStatusRequest;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.AdminTaiKhoanService;

/**
 * M38 — quản trị viên quản lý tài khoản, đường dẫn /api/v1/admin/accounts.
 * Chỉ người có vai trò ADMIN được truy cập (SecurityConfig đã quy định
 * /api/v1/admin/** → ADMIN).
 */
@RestController
@RequestMapping("/api/v1/admin/accounts")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminTaiKhoanController {

    private final AdminTaiKhoanService adminTaiKhoanService;

    /**
     * Danh sách tài khoản, có thể lọc theo vai trò và trạng thái, phân trang.
     */
    @GetMapping
    public ResponseEntity<Page<AdminTaiKhoanListItemResponse>> danhSach(
            @RequestParam(required = false) VaiTroTaiKhoan role,
            @RequestParam(required = false) TrangThaiTaiKhoan status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int soTrang = Math.max(page, 0);
        int kichThuoc = size <= 0 ? 20 : Math.min(size, 100);
        PageRequest pageable = PageRequest.of(soTrang, kichThuoc,
                Sort.by(Sort.Direction.ASC, "accountId"));

        return ResponseEntity.ok(adminTaiKhoanService.list(role, status, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminTaiKhoanDetailResponse> chiTiet(@PathVariable Long id) {
        return ResponseEntity.ok(adminTaiKhoanService.getDetail(id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Void> doiTrangThai(
            @PathVariable Long id,
            @RequestBody AdminTaiKhoanStatusRequest request,
            Authentication authentication) {

        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        adminTaiKhoanService.capNhatTrangThai(id, principal.accountId(), request);
        return ResponseEntity.ok().build();
    }
}
