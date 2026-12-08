package vn.tuyendung.backend.auth.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import vn.tuyendung.backend.auth.dto.UngTuyenListItemResponse;
import vn.tuyendung.backend.auth.dto.UngTuyenRequest;
import vn.tuyendung.backend.auth.dto.UngTuyenResponse;
import vn.tuyendung.backend.auth.dto.UngTuyenRutResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.UngTuyenService;

/**
 * M18/M20/FR-17, UC-11, UC-12 — ứng viên nộp hồ sơ, theo dõi Hồ sơ đã nộp và rút hồ sơ.
 */
@RestController
@RequestMapping("/api/v1/candidates/me/applications")
@PreAuthorize("hasRole('CANDIDATE')")
public class UngTuyenController {

    private final UngTuyenService ungTuyenService;

    public UngTuyenController(UngTuyenService ungTuyenService) {
        this.ungTuyenService = ungTuyenService;
    }

    @PostMapping
    public ResponseEntity<UngTuyenResponse> apply(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody UngTuyenRequest request) {
        UngTuyenResponse response = ungTuyenService.apply(principal.toTaiKhoan(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public List<UngTuyenListItemResponse> list(@AuthenticationPrincipal AuthenticatedUser principal) {
        return ungTuyenService.list(principal.toTaiKhoan());
    }

    @PostMapping("/{applicationId}/withdraw")
    public UngTuyenRutResponse withdraw(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long applicationId) {
        return ungTuyenService.withdraw(principal.toTaiKhoan(), applicationId);
    }
}
