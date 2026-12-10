package vn.tuyendung.backend.candidate.controller;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tuyendung.backend.candidate.dto.EducationListRequest;
import vn.tuyendung.backend.candidate.dto.EducationResponse;
import vn.tuyendung.backend.candidate.dto.ExperienceListRequest;
import vn.tuyendung.backend.candidate.dto.ExperienceResponse;
import vn.tuyendung.backend.candidate.dto.ProfileConfirmResponse;
import vn.tuyendung.backend.candidate.dto.ProfileConfirmScreenResponse;
import vn.tuyendung.backend.candidate.dto.SkillListRequest;
import vn.tuyendung.backend.candidate.dto.SkillResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.candidate.service.HoSoXacNhanService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/candidates/me")
@PreAuthorize("hasRole('CANDIDATE')")
public class HoSoXacNhanController {

    private final HoSoXacNhanService hoSoXacNhanService;

    public HoSoXacNhanController(HoSoXacNhanService hoSoXacNhanService) {
        this.hoSoXacNhanService = hoSoXacNhanService;
    }

    @GetMapping("/profile/confirm")
    public ProfileConfirmScreenResponse getScreen(@AuthenticationPrincipal AuthenticatedUser principal) {
        return hoSoXacNhanService.getScreen(principal.toTaiKhoan());
    }

    @GetMapping("/skills")
    public List<SkillResponse> listSkills(@AuthenticationPrincipal AuthenticatedUser principal) {
        return hoSoXacNhanService.listSkills(principal.toTaiKhoan());
    }

    @PutMapping("/skills")
    public List<SkillResponse> replaceSkills(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody SkillListRequest request) {
        return hoSoXacNhanService.replaceSkills(principal.toTaiKhoan(), request);
    }

    @PutMapping("/experiences")
    public List<ExperienceResponse> replaceExperiences(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ExperienceListRequest request) {
        return hoSoXacNhanService.replaceExperiences(principal.toTaiKhoan(), request);
    }

    @PutMapping("/educations")
    public List<EducationResponse> replaceEducations(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody EducationListRequest request) {
        return hoSoXacNhanService.replaceEducations(principal.toTaiKhoan(), request);
    }

    @PutMapping("/profile/confirm")
    public ProfileConfirmResponse confirm(@AuthenticationPrincipal AuthenticatedUser principal) {
        return hoSoXacNhanService.confirm(principal.toTaiKhoan());
    }
}
