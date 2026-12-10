package vn.tuyendung.backend.admin.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.admin.dto.AdminTinApproveRequest;
import vn.tuyendung.backend.admin.dto.AdminTinDecisionResponse;
import vn.tuyendung.backend.admin.dto.AdminTinDetailResponse;
import vn.tuyendung.backend.admin.dto.AdminTinPendingPageResponse;
import vn.tuyendung.backend.admin.dto.AdminTinRejectRequest;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.admin.service.AdminTinTuyenDungService;

/**
 * QT-09 / M25–M26: quản trị viên xem danh sách tin chờ duyệt, mở toàn văn từng tin
 * và duyệt/từ chối tin (từ chối bắt buộc có lý do).
 */
@RestController
@RequestMapping("/api/v1/admin/jobs")
@PreAuthorize("hasRole('ADMIN')")
@Slf4j
@RequiredArgsConstructor
public class AdminTinTuyenDungController {

    private final AdminTinTuyenDungService adminTinTuyenDungService;

    /**
     * Danh sách tin đang chờ duyệt, sắp theo ngày gửi tăng dần (tin gửi lâu nhất trước).
     */
    @GetMapping
    public AdminTinPendingPageResponse danhSachChoDuyet(
            @RequestParam(name = "status", required = false) TrangThaiTin status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return adminTinTuyenDungService.list(status, page, size);
    }

    /** Toàn văn một tin (mọi trạng thái) để quản trị viên đối chiếu trước khi duyệt/từ chối. */
    @GetMapping("/{jobId}")
    public AdminTinDetailResponse xemToanVanTin(@PathVariable Long jobId) {
        return adminTinTuyenDungService.getDetail(jobId);
    }

    /**
     * M26/M27 — duyệt tin đang chờ duyệt. {@code deadline} tuỳ chọn; bỏ trống thì dùng hạn hiện
     * có (nếu còn hiệu lực) hoặc ngày duyệt + 30 (QT-09 bước 2, BR-07). Tin được đưa vào hàng đợi
     * phân tích và sinh vector bất đồng bộ (FR-15).
     */
    @PostMapping("/{jobId}/approve")
    public AdminTinDecisionResponse duyetTin(
            @PathVariable Long jobId,
            @RequestBody(required = false) AdminTinApproveRequest request) {
        AdminTinDecisionResponse response = adminTinTuyenDungService.approve(
                jobId, request != null ? request.deadline() : null);
        log.info("Duyệt tin job_id={}", jobId);
        return response;
    }

    /** M26 — từ chối tin đang chờ duyệt kèm lý do bắt buộc (QT-09 bước 4, E2/BR-06). */
    @PostMapping("/{jobId}/reject")
    public AdminTinDecisionResponse tuChoiTin(
            @PathVariable Long jobId,
            @RequestBody(required = false) AdminTinRejectRequest request) {
        AdminTinDecisionResponse response = adminTinTuyenDungService.reject(
                jobId, request != null ? request.reason() : null);
        log.info("Từ chối tin job_id={}", jobId);
        return response;
    }
}
