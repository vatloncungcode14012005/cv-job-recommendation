package vn.tuyendung.backend.employer.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import vn.tuyendung.backend.employer.dto.CapNhatTrangThaiUngTuyenRequest;
import vn.tuyendung.backend.employer.dto.CapNhatTrangThaiUngTuyenResponse;
import vn.tuyendung.backend.employer.dto.UngVienHoSoChiTietResponse;
import vn.tuyendung.backend.employer.dto.UngVienUngTuyenPageResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.employer.service.UngTuyenNhaTuyenDungService;

/**
 * M28–M30 (QT-10) — nhà tuyển dụng xem danh sách hồ sơ ứng tuyển của tin mình đăng
 * (sắp giảm dần theo điểm phù hợp đã chốt lúc ứng viên nộp), mở chi tiết hồ sơ + CV ứng viên,
 * đánh dấu Đã xem và cập nhật trạng thái kèm ghi chú.
 */
@RestController
@RequestMapping("/api/v1/employers/me/jobs")
@PreAuthorize("hasRole('EMPLOYER')")
public class UngTuyenNhaTuyenDungController {

    private final UngTuyenNhaTuyenDungService ungTuyenNhaTuyenDungService;

    public UngTuyenNhaTuyenDungController(UngTuyenNhaTuyenDungService ungTuyenNhaTuyenDungService) {
        this.ungTuyenNhaTuyenDungService = ungTuyenNhaTuyenDungService;
    }

    @GetMapping("/{jobId}/applications")
    public UngVienUngTuyenPageResponse danhSachHoSo(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return ungTuyenNhaTuyenDungService.list(principal.accountId(), jobId, page, size);
    }

    /** M29 — chi tiết hồ sơ ứng viên; hồ sơ đang `SUBMITTED` được chuyển sang `VIEWED`. */
    @GetMapping("/{jobId}/applications/{applicationId}")
    public UngVienHoSoChiTietResponse chiTietHoSo(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId,
            @PathVariable Long applicationId) {
        return ungTuyenNhaTuyenDungService.detail(principal.accountId(), jobId, applicationId);
    }

    /**
     * M30 — đổi trạng thái hồ sơ theo ma trận Bảng 5.20 kèm ghi chú; bước chuyển sai trả
     * 409 `UNG_TUYEN_INVALID_STATUS` (QT-10 E1).
     */
    @PutMapping("/{jobId}/applications/{applicationId}/status")
    public CapNhatTrangThaiUngTuyenResponse capNhatTrangThai(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId,
            @PathVariable Long applicationId,
            @Valid @RequestBody CapNhatTrangThaiUngTuyenRequest request) {
        return ungTuyenNhaTuyenDungService.updateStatus(
                principal.accountId(), jobId, applicationId, request);
    }

    /** Bảng 5.41 — đánh dấu đã xem hồ sơ (SUBMITTED → VIEWED). */
    @PutMapping("/{jobId}/applications/{applicationId}/viewed")
    public CapNhatTrangThaiUngTuyenResponse danhDauDaXem(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId,
            @PathVariable Long applicationId) {
        return ungTuyenNhaTuyenDungService.markViewed(principal.accountId(), jobId, applicationId);
    }

    /** M29 — tải CV ứng viên đã dùng để ứng tuyển vào tin này (BR-05). */
    @GetMapping("/{jobId}/applications/{applicationId}/cv")
    public ResponseEntity<byte[]> taiCv(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId,
            @PathVariable Long applicationId) {
        UngTuyenNhaTuyenDungService.CvFile file =
                ungTuyenNhaTuyenDungService.cvFile(principal.accountId(), jobId, applicationId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.data());
    }
}
