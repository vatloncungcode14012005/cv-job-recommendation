package vn.tuyendung.backend.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import vn.tuyendung.backend.auth.entity.Cv;
import vn.tuyendung.backend.auth.entity.LoaiTepCv;
import vn.tuyendung.backend.auth.entity.TrangThaiTrichXuat;
import vn.tuyendung.backend.auth.repository.CvRepository;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CvExtractionServiceTest {

    private static final byte[] PDF_BYTES = "%PDF-1.4\nnoi dung".getBytes(StandardCharsets.UTF_8);

    @Mock
    private CvRepository cvRepository;

    @Mock
    private CvStorageService cvStorageService;

    @Mock
    private AiExtractionClient aiExtractionClient;

    private CvExtractionService service;

    @BeforeEach
    void setUp() {
        service = new CvExtractionService(cvRepository, cvStorageService, aiExtractionClient);
    }

    @Test
    void extractStoresTextAndMarksDone() {
        Cv cv = cv(6L, TrangThaiTrichXuat.PENDING);
        when(cvRepository.findById(6L)).thenReturn(Optional.of(cv));
        when(cvStorageService.doc("3/a.pdf")).thenReturn(PDF_BYTES);
        when(aiExtractionClient.extractText(eq("cv.pdf"), eq(MediaType.APPLICATION_PDF), any(byte[].class)))
                .thenReturn("Nguyen Van A - Backend Developer");
        when(cvRepository.updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.DONE), any(), any(OffsetDateTime.class))).thenReturn(1);

        service.extract(6L);

        verify(cvRepository).updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.DONE), eq("Nguyen Van A - Backend Developer"),
                any(OffsetDateTime.class));
        // M11: trích xuất xong thì hồ sơ chuyển từ NO_CV sang PENDING_CONFIRM.
        verify(cvRepository).markProfilePendingConfirm(6L);
    }

    @Test
    void extractMarksFailedWhenAiCallFails() {
        Cv cv = cv(6L, TrangThaiTrichXuat.PENDING);
        when(cvRepository.findById(6L)).thenReturn(Optional.of(cv));
        when(cvStorageService.doc("3/a.pdf")).thenReturn(PDF_BYTES);
        when(aiExtractionClient.extractText(anyString(), any(MediaType.class), any(byte[].class)))
                .thenThrow(new AiExtractionException("Không gọi được dịch vụ trích xuất CV."));

        service.extract(6L);

        verify(cvRepository).updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.FAILED), eq(null), any(OffsetDateTime.class));
        verify(cvRepository, never()).markProfilePendingConfirm(any(Long.class));
    }

    @Test
    void extractMarksFailedWhenFileCannotBeRead() {
        Cv cv = cv(6L, TrangThaiTrichXuat.PENDING);
        when(cvRepository.findById(6L)).thenReturn(Optional.of(cv));
        when(cvStorageService.doc("3/a.pdf")).thenThrow(new UncheckedIOException(
                new java.io.IOException("mat tep")));

        service.extract(6L);

        verifyNoInteractions(aiExtractionClient);
        verify(cvRepository).updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.FAILED), eq(null), any(OffsetDateTime.class));
    }

    @Test
    void extractSkipsDeletedCv() {
        Cv cv = cv(6L, TrangThaiTrichXuat.PENDING);
        cv.setDeletedAt(OffsetDateTime.now());
        when(cvRepository.findById(6L)).thenReturn(Optional.of(cv));

        service.extract(6L);

        verifyNoInteractions(aiExtractionClient);
        verify(cvRepository, never()).updateExtractionResult(
                any(Long.class), any(TrangThaiTrichXuat.class), any(), any(OffsetDateTime.class));
    }

    @Test
    void extractSkipsCvAlreadyDone() {
        Cv cv = cv(6L, TrangThaiTrichXuat.DONE);
        when(cvRepository.findById(6L)).thenReturn(Optional.of(cv));

        service.extract(6L);

        verifyNoInteractions(aiExtractionClient);
        verifyNoInteractions(cvStorageService);
    }

    @Test
    void extractSkipsMissingCv() {
        when(cvRepository.findById(6L)).thenReturn(Optional.empty());

        service.extract(6L);

        verifyNoInteractions(aiExtractionClient);
        verify(cvRepository, never()).updateExtractionResult(
                any(Long.class), any(TrangThaiTrichXuat.class), any(), any(OffsetDateTime.class));
    }

    @Test
    void extractTruncatesVeryLongText() {
        Cv cv = cv(6L, TrangThaiTrichXuat.PENDING);
        when(cvRepository.findById(6L)).thenReturn(Optional.of(cv));
        when(cvStorageService.doc("3/a.pdf")).thenReturn(PDF_BYTES);
        when(aiExtractionClient.extractText(anyString(), any(MediaType.class), any(byte[].class)))
                .thenReturn("x".repeat(CvExtractionService.MAX_TEXT_CHARS + 100));

        service.extract(6L);

        ArgumentCaptor<String> textCaptor = ArgumentCaptor.forClass(String.class);
        verify(cvRepository).updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.DONE), textCaptor.capture(), any(OffsetDateTime.class));
        assertThat(textCaptor.getValue()).hasSize(CvExtractionService.MAX_TEXT_CHARS);
    }

    private Cv cv(Long cvId, TrangThaiTrichXuat status) {
        Cv cv = new Cv();
        cv.setCvId(cvId);
        cv.setFileName("a.pdf");
        cv.setFilePath("3/a.pdf");
        cv.setFileType(LoaiTepCv.PDF);
        cv.setFileSizeKb(1);
        cv.setUploadedAt(OffsetDateTime.now());
        cv.setUpdatedAt(OffsetDateTime.now());
        cv.setIsPrimary(true);
        cv.setExtractionStatus(status);
        return cv;
    }
}
