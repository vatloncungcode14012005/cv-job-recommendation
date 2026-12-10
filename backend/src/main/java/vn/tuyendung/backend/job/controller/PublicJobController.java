package vn.tuyendung.backend.job.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.job.dto.PublicJobDetailResponse;
import vn.tuyendung.backend.job.dto.PublicJobListItemResponse;
import vn.tuyendung.backend.job.dto.PublicJobPageResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.job.service.PublicJobService;

/**
 * M12/M13 (QT-05/FR-16, UC-04) — tìm kiếm và xem chi tiết tin tuyển dụng công khai.
 * Không bắt buộc đăng nhập; nếu có access token hợp lệ thì chi tiết tin kèm điểm phù hợp.
 */
@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
public class PublicJobController {

    private final PublicJobService publicJobService;

    @GetMapping
    public PublicJobPageResponse danhSachTin(
            @RequestParam(name = "q", required = false) String keyword,
            @RequestParam(name = "industryId", required = false) Long industryId,
            @RequestParam(name = "location", required = false) String location,
            @RequestParam(name = "salaryMin", required = false) String salaryMin,
            @RequestParam(name = "workType", required = false) String workType,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return publicJobService.search(keyword, industryId, location, salaryMin, workType, page, size);
    }

    @GetMapping("/{jobId}")
    public PublicJobDetailResponse chiTietTin(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId) {
        Long accountId = principal == null ? null : principal.accountId();
        return publicJobService.get(jobId, accountId);
    }

    @GetMapping("/{jobId}/similar")
    public List<PublicJobListItemResponse> tinTuongTu(
            @PathVariable Long jobId,
            @RequestParam(name = "limit", defaultValue = "5") int limit) {
        return publicJobService.getSimilarJobs(jobId, limit);
    }
}
