package vn.tuyendung.backend.admin.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.admin.dto.AdminThongKeResponse;
import vn.tuyendung.backend.admin.service.AdminThongKeService;

/** M40 — thống kê cơ bản cho quản trị viên, đường dẫn /api/v1/admin/statistics.
 * Chỉ người có vai trò ADMIN được truy cập.
 */
@RestController
@RequestMapping("/api/v1/admin/stats")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminThongKeController {

    private final AdminThongKeService thongKeService;

    @GetMapping
    public ResponseEntity<AdminThongKeResponse> xemThongKe() {
        return ResponseEntity.ok(thongKeService.thongKe());
    }
}
