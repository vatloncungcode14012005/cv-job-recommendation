package vn.tuyendung.backend.auth.controller;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.auth.dto.AdminDanhMucCreateRequest;
import vn.tuyendung.backend.auth.dto.AdminDanhMucUpdateRequest;
import vn.tuyendung.backend.auth.dto.AdminDanhMucListItemResponse;
import vn.tuyendung.backend.auth.dto.AdminDanhMucDetailResponse;
import vn.tuyendung.backend.auth.entity.LoaiDanhMuc;
import vn.tuyendung.backend.auth.service.DanhMucService;

/**
 * M39 — quản trị viênQuảng trị danh mục ngành nghề/kỹ năng.
 * Đường dẫn /api/v1/admin/danh-muc, chỉ người có vai trò ADMIN.
 */
@RestController
@RequestMapping("/api/v1/admin/danh-muc")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminDanhMucController {

    private final DanhMucService danhMucService;

    @GetMapping
    public ResponseEntity<List<AdminDanhMucListItemResponse>> danhSach(
            @RequestParam(required = false) LoaiDanhMuc type,
            @RequestParam(required = false) Boolean onlyActive,
            @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        List<AdminDanhMucListItemResponse> items = danhMucService.danhSach(
                type, onlyActive, from, to, page, size);
        return ResponseEntity.ok(items);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminDanhMucDetailResponse> chiTiet(@PathVariable Long id) {
        return ResponseEntity.ok(danhMucService.chiTiet(id));
    }

    @PostMapping
    public ResponseEntity<Long> tao(@RequestBody AdminDanhMucCreateRequest request) {
        Long categoryId = danhMucService.tao(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryId);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> capNhat(
            @PathVariable Long id,
            @RequestBody AdminDanhMucUpdateRequest request) {
        danhMucService.capNhat(id, request);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> xoa(@PathVariable Long id) {
        danhMucService.xoa(id);
        return ResponseEntity.noContent().build();
    }
}
