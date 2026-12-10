package vn.tuyendung.backend.candidate.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.tuyendung.backend.candidate.dto.PhanHoiResponse;
import vn.tuyendung.backend.candidate.dto.SavedJobListItemResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.candidate.service.PhanHoiService;

/**
 * M35/QT-12 — ứng viên xem, lưu và bỏ lưu Việc làm đã lưu.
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

    @PostMapping("/{jobId}")
    public ResponseEntity<PhanHoiResponse> luuTin(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(phanHoiService.saveJob(principal.toTaiKhoan(), jobId));
    }

    @DeleteMapping("/{jobId}")
    public ResponseEntity<Void> boLuuTin(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long jobId) {
        phanHoiService.unsaveJob(principal.toTaiKhoan(), jobId);
        return ResponseEntity.noContent().build();
    }
}
