package vn.tuyendung.backend.auth.controller;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tuyendung.backend.auth.dto.EducationListRequest;
import vn.tuyendung.backend.auth.dto.EducationResponse;
import vn.tuyendung.backend.auth.dto.ExperienceListRequest;
import vn.tuyendung.backend.auth.dto.ExperienceResponse;
import vn.tuyendung.backend.auth.dto.ProfileConfirmResponse;
import vn.tuyendung.backend.auth.dto.ProfileConfirmScreenResponse;
import vn.tuyendung.backend.auth.dto.SkillListRequest;
import vn.tuyendung.backend.auth.dto.SkillResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.auth.service.HoSoXacNhanService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/candidates/me")
@PreAuthorize("hasRole('CANDIDATE')")
public class HoSoXacNhanController {

    private final HoSoXacNhanService hoSoXacNhanService;

    public HoSoXacNhanController(HoSoXacNhanService hoSoXacNhanService) {
        this.hoSoXacNhanService = hoSoXacNhanService;
    }

    @GetMapping("/ho-so/xac-nhan")
    public ProfileConfirmScreenResponse getScreen(@AuthenticationPrincipal AuthenticatedUser principal) {
        return hoSoXacNhanService.getScreen(principal.toTaiKhoan());
    }

    @PutMapping("/ky-nang")
    public List<SkillResponse> replaceSkills(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody SkillListRequest request) {
        return hoSoXacNhanService.replaceSkills(principal.toTaiKhoan(), request);
    }

    @PutMapping("/kinh-nghiem")
    public List<ExperienceResponse> replaceExperiences(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ExperienceListRequest request) {
        return hoSoXacNhanService.replaceExperiences(principal.toTaiKhoan(), request);
    }

    @PutMapping("/hoc-van")
    public List<EducationResponse> replaceEducations(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody EducationListRequest request) {
        return hoSoXacNhanService.replaceEducations(principal.toTaiKhoan(), request);
    }

    @PostMapping("/ho-so/xac-nhan")
    public ProfileConfirmResponse confirm(@AuthenticationPrincipal AuthenticatedUser principal) {
        return hoSoXacNhanService.confirm(principal.toTaiKhoan());
    }
}
