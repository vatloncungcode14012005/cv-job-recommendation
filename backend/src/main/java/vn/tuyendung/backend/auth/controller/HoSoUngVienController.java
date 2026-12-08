package vn.tuyendung.backend.auth.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tuyendung.backend.auth.dto.HoSoResponse;
import vn.tuyendung.backend.auth.dto.ProfileCreateRequest;
import vn.tuyendung.backend.auth.dto.ProfileUpdateRequest;
import vn.tuyendung.backend.auth.dto.VisibilityUpdateRequest;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.HoSoDaTonTaiException;
import vn.tuyendung.backend.auth.service.HoSoNotFoundException;
import vn.tuyendung.backend.auth.service.HoSoUngVienService;


@RestController
@RequestMapping("/api/v1/candidates")
@PreAuthorize("hasRole('CANDIDATE')")
public class HoSoUngVienController {

    private final HoSoUngVienService hoSoUngVienService;

    public HoSoUngVienController(HoSoUngVienService hoSoUngVienService) {
        this.hoSoUngVienService = hoSoUngVienService;
    }

    @PostMapping("/me/ho-so")
    public ResponseEntity<HoSoResponse> createHoSo(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ProfileCreateRequest request) {
        if (principal.role() != VaiTroTaiKhoan.CANDIDATE) {
            throw new org.springframework.security.access.AccessDeniedException("Chỉ ứng viên mới có thể quản lý hồ sơ.");
        }
        HoSoResponse response = hoSoUngVienService.createHoSo(principal.toTaiKhoan(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/me/ho-so")
    public ResponseEntity<HoSoResponse> getHoSo(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        HoSoResponse response = hoSoUngVienService.getHoSo(principal.toTaiKhoan());
        return ResponseEntity.ok(response);
    }

    @PutMapping("/me/ho-so")
    public ResponseEntity<HoSoResponse> updateHoSo(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ProfileUpdateRequest request) {
        HoSoResponse response = hoSoUngVienService.updateHoSo(principal.toTaiKhoan(), request);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/me/ho-so/visibility")
    public ResponseEntity<HoSoResponse> updateVisibility(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody VisibilityUpdateRequest request) {
        HoSoResponse response = hoSoUngVienService.updateVisibility(
                principal.toTaiKhoan(), request.visibilityFlag());
        return ResponseEntity.ok(response);
    }
}
