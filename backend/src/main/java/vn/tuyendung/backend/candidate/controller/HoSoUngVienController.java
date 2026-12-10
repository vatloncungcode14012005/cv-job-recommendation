package vn.tuyendung.backend.candidate.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tuyendung.backend.candidate.dto.HoSoResponse;
import vn.tuyendung.backend.common.dto.MessageResponse;
import vn.tuyendung.backend.candidate.dto.ProfileCreateRequest;
import vn.tuyendung.backend.candidate.dto.ProfileUpdateRequest;
import vn.tuyendung.backend.candidate.dto.VisibilityUpdateRequest;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.candidate.service.HoSoUngVienService;

@RestController
@RequestMapping("/api/v1/candidates")
@PreAuthorize("hasRole('CANDIDATE')")
public class HoSoUngVienController {

    private final HoSoUngVienService hoSoUngVienService;

    public HoSoUngVienController(HoSoUngVienService hoSoUngVienService) {
        this.hoSoUngVienService = hoSoUngVienService;
    }

    @PostMapping("/me/profile")
    public ResponseEntity<HoSoResponse> createHoSo(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ProfileCreateRequest request) {
        if (principal.role() != VaiTroTaiKhoan.CANDIDATE) {
            throw new org.springframework.security.access.AccessDeniedException("Chỉ ứng viên mới có thể quản lý hồ sơ.");
        }
        HoSoResponse response = hoSoUngVienService.createHoSo(principal.toTaiKhoan(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/me/profile")
    public ResponseEntity<HoSoResponse> getHoSo(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        HoSoResponse response = hoSoUngVienService.getHoSo(principal.toTaiKhoan());
        return ResponseEntity.ok(response);
    }

    @PutMapping("/me/profile")
    public ResponseEntity<HoSoResponse> updateHoSo(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ProfileUpdateRequest request) {
        HoSoResponse response = hoSoUngVienService.updateHoSo(principal.toTaiKhoan(), request);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/me/visibility")
    public ResponseEntity<HoSoResponse> updateVisibility(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody VisibilityUpdateRequest request) {
        HoSoResponse response = hoSoUngVienService.updateVisibility(
                principal.toTaiKhoan(), request.visibilityFlag());
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/me")
    public ResponseEntity<MessageResponse> withdrawConsentAndDelete(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        hoSoUngVienService.withdrawConsentAndDeleteData(principal.toTaiKhoan());
        return ResponseEntity.ok(new MessageResponse(
                "Đã rút đồng ý và xóa dữ liệu cá nhân theo yêu cầu."));
    }
}
