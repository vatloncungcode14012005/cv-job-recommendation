package vn.tuyendung.backend.candidate.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import vn.tuyendung.backend.candidate.dto.PhanHoiRequest;
import vn.tuyendung.backend.candidate.dto.PhanHoiResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.candidate.service.PhanHoiService;

/**
 * M34/FR-25, QT-12 — ứng viên ghi nhận một hành động phản hồi trên tin tuyển dụng.
 */
@RestController
@RequestMapping("/api/v1/feedback")
@PreAuthorize("hasRole('CANDIDATE')")
public class PhanHoiController {

    private final PhanHoiService phanHoiService;

    public PhanHoiController(PhanHoiService phanHoiService) {
        this.phanHoiService = phanHoiService;
    }

    @PostMapping
    public ResponseEntity<PhanHoiResponse> ghiNhan(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody PhanHoiRequest request) {
        PhanHoiResponse response = phanHoiService.record(principal.toTaiKhoan(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
