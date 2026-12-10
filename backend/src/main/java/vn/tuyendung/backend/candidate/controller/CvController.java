package vn.tuyendung.backend.candidate.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.tuyendung.backend.candidate.dto.CvExtractionResponse;
import vn.tuyendung.backend.candidate.dto.CvResponse;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.candidate.service.CvService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/candidates/me/cvs")
@PreAuthorize("hasRole('CANDIDATE')")
public class CvController {

    private final CvService cvService;

    public CvController(CvService cvService) {
        this.cvService = cvService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CvResponse> uploadCv(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestPart("file") MultipartFile file) {
        CvResponse response = cvService.upload(principal.toTaiKhoan(), file);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public List<CvResponse> listCv(@AuthenticationPrincipal AuthenticatedUser principal) {
        return cvService.list(principal.toTaiKhoan());
    }

    @DeleteMapping("/{cvId}")
    public ResponseEntity<Void> deleteCv(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long cvId) {
        cvService.delete(principal.toTaiKhoan(), cvId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{cvId}/extraction")
    public CvExtractionResponse getExtraction(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long cvId) {
        return cvService.getExtraction(principal.toTaiKhoan(), cvId);
    }

    @PutMapping("/{cvId}/primary")
    public CvResponse setPrimaryCv(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long cvId) {
        return cvService.setPrimary(principal.toTaiKhoan(), cvId);
    }
}
