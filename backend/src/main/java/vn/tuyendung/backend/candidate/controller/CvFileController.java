package vn.tuyendung.backend.candidate.controller;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tuyendung.backend.auth.security.AuthenticatedUser;
import vn.tuyendung.backend.candidate.service.CvFileService;

import java.nio.charset.StandardCharsets;

/**
 * FR-06 / FR-10 / NFR-06 — tải hoặc xem tệp CV thống nhất qua {@code GET /api/v1/cvs/{cvId}/file}.
 */
@RestController
@RequestMapping("/api/v1/cvs")
@PreAuthorize("hasAnyRole('CANDIDATE', 'EMPLOYER')")
public class CvFileController {

    private final CvFileService cvFileService;

    public CvFileController(CvFileService cvFileService) {
        this.cvFileService = cvFileService;
    }

    @GetMapping("/{cvId}/file")
    public ResponseEntity<byte[]> downloadCvFile(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long cvId) {
        CvFileService.CvFileData file = cvFileService.loadFile(
                principal.accountId(), principal.role(), cvId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.data());
    }
}

