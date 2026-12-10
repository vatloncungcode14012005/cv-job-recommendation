package vn.tuyendung.backend.admin.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.admin.dto.AdminTaiKhoanDetailResponse;
import vn.tuyendung.backend.admin.dto.AdminTaiKhoanListItemResponse;
import vn.tuyendung.backend.admin.dto.AdminTaiKhoanStatusRequest;
import vn.tuyendung.backend.admin.dto.AdminUserPageResponse;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.admin.service.AdminTaiKhoanService;

/**
 * M38 — quản trị viên quản lý tài khoản qua {@code /api/v1/admin/users}.
 */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminTaiKhoanController {

    private final AdminTaiKhoanService adminTaiKhoanService;

    @GetMapping
    public ResponseEntity<AdminUserPageResponse> danhSach(
            @RequestParam(required = false) VaiTroTaiKhoan role,
            @RequestParam(required = false) TrangThaiTaiKhoan status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int soTrang = Math.max(page, 0);
        int kichThuoc = size <= 0 ? 20 : Math.min(size, 100);
        PageRequest pageable = PageRequest.of(soTrang, kichThuoc,
                Sort.by(Sort.Direction.ASC, "accountId"));

        Page<AdminTaiKhoanListItemResponse> result = adminTaiKhoanService.list(role, status, pageable);
        return ResponseEntity.ok(new AdminUserPageResponse(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminTaiKhoanDetailResponse> chiTiet(@PathVariable Long id) {
        return ResponseEntity.ok(adminTaiKhoanService.getDetail(id));
    }

    @PutMapping("/{userId}/status")
    public ResponseEntity<Void> doiTrangThai(
            @PathVariable Long userId,
            @RequestBody AdminTaiKhoanStatusRequest request,
            Authentication authentication) {

        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        adminTaiKhoanService.capNhatTrangThai(userId, principal.accountId(), request);
        return ResponseEntity.ok().build();
    }
}
