package vn.tuyendung.backend.auth.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.auth.dto.TinTuyenDungPageResponse;
import vn.tuyendung.backend.auth.dto.TinTuyenDungRequest;
import vn.tuyendung.backend.auth.dto.TinTuyenDungResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.TinTuyenDungService;

@RestController
@RequestMapping("/api/v1/employers/me/jobs")
@PreAuthorize("hasRole('EMPLOYER')")
@Slf4j
@RequiredArgsConstructor
public class TinTuyenDungController {

    private final TinTuyenDungService tinTuyenDungService;

    @PostMapping
    public ResponseEntity<TinTuyenDungResponse> taoNhap(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody TinTuyenDungRequest request) {
        TinTuyenDungResponse response = tinTuyenDungService.create(principal.accountId(), request);
        log.info("Tạo nháp tin job_id={} cho account_id={}", response.jobId(), principal.accountId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{jobId}")
    public TinTuyenDungResponse suaNhap(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId,
            @Valid @RequestBody TinTuyenDungRequest request) {
        return tinTuyenDungService.update(principal.accountId(), jobId, request);
    }

    /**
     * M24 — danh sách tin của nhà tuyển dụng kèm trạng thái và số hồ sơ ứng tuyển.
     * {@code status} tuỳ chọn (DRAFT/PENDING/APPROVED/REJECTED/CLOSED), có phân trang.
     */
    @GetMapping
    public TinTuyenDungPageResponse danhSachTin(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return tinTuyenDungService.list(principal.accountId(), status, page, size);
    }

    @GetMapping("/{jobId}")
    public TinTuyenDungResponse xemTin(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId) {
        return tinTuyenDungService.get(principal.accountId(), jobId);
    }

    @DeleteMapping("/{jobId}")
    public ResponseEntity<Void> xoaNhap(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId) {
        tinTuyenDungService.delete(principal.accountId(), jobId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{jobId}/submit")
    public TinTuyenDungResponse guiDuyet(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId) {
        TinTuyenDungResponse response = tinTuyenDungService.submit(principal.accountId(), jobId);
        log.info("Gửi duyệt tin job_id={} cho account_id={}", jobId, principal.accountId());
        return response;
    }

    @PostMapping("/{jobId}/close")
    public TinTuyenDungResponse dongTin(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId) {
        TinTuyenDungResponse response = tinTuyenDungService.close(principal.accountId(), jobId);
        log.info("Đóng tin job_id={} cho account_id={}", jobId, principal.accountId());
        return response;
    }
}
