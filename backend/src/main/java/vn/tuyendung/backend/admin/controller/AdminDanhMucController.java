package vn.tuyendung.backend.admin.controller;

import java.time.OffsetDateTime;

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
import vn.tuyendung.backend.admin.dto.AdminCategoryPageResponse;
import vn.tuyendung.backend.admin.dto.AdminDanhMucCreateRequest;
import vn.tuyendung.backend.admin.dto.AdminDanhMucDetailResponse;
import vn.tuyendung.backend.admin.dto.AdminDanhMucUpdateRequest;
import vn.tuyendung.backend.common.entity.LoaiDanhMuc;
import vn.tuyendung.backend.admin.service.DanhMucService;

/**
 * M39 — quản trị viên quản lý danh mục ngành nghề/kỹ năng qua {@code /api/v1/admin/categories}.
 */
@RestController
@RequestMapping("/api/v1/admin/categories")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminDanhMucController {

    private final DanhMucService danhMucService;

    @GetMapping
    public ResponseEntity<AdminCategoryPageResponse> danhSach(
            @RequestParam(required = false) LoaiDanhMuc type,
            @RequestParam(required = false) Boolean onlyActive,
            @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return ResponseEntity.ok(danhMucService.danhSachPhanTrang(
                type, onlyActive, from, to, page, size));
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
