package vn.tuyendung.backend.auth.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.tuyendung.backend.auth.dto.SavedJobListItemResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.PhanHoiService;

/**
 * M35/QT-12 — ứng viên xem khối Việc làm đã lưu (suy ra từ sự kiện SAVE/UNSAVE gần nhất).
 */
@RestController
@RequestMapping("/api/v1/candidates/me/saved-jobs")
@PreAuthorize("hasRole('CANDIDATE')")
public class SavedJobController {

    private final PhanHoiService phanHoiService;

    public SavedJobController(PhanHoiService phanHoiService) {
        this.phanHoiService = phanHoiService;
    }

    @GetMapping
    public List<SavedJobListItemResponse> danhSach(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        return phanHoiService.listSaved(principal.toTaiKhoan());
    }
}
