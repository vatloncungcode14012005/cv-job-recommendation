package vn.tuyendung.backend.employer.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.employer.dto.HoSoCongTyDTO;
import vn.tuyendung.backend.employer.dto.HoSoCongTyResult;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.employer.service.CongTyService;

@RestController
@RequestMapping("/api/v1/employers/me/company")
@PreAuthorize("hasRole('EMPLOYER')")
@Slf4j
@RequiredArgsConstructor
public class CongTyController {

    private final CongTyService congTyService;

    @GetMapping
    public ResponseEntity<HoSoCongTyDTO> getHoSoCongTy(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        return congTyService.getHoSo(principal.accountId())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping
    public ResponseEntity<HoSoCongTyDTO> capNhatHoSoCongTy(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody HoSoCongTyDTO dto) {
        HoSoCongTyResult result = congTyService.capNhatHoSo(principal.accountId(), dto);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        log.info("Lưu hồ sơ công ty company_id={} cho account_id={} ({})",
                result.hoSo().getCompanyId(), principal.accountId(), status);
        return ResponseEntity.status(status).body(result.hoSo());
    }
}
