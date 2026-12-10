package vn.tuyendung.backend.candidate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.repository.CvRepository;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CvFilePurgeServiceTest {

    @Mock
    private CvRepository cvRepository;

    @Mock
    private CvStorageService cvStorageService;

    private CvFilePurgeService service;

    @BeforeEach
    void setUp() {
        service = new CvFilePurgeService(cvRepository, cvStorageService);
    }

    @Test
    void purgesExpiredSoftDeletedFilesAndMarksPurgedAt() {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-09T02:30:00Z");
        Cv expired = new Cv();
        expired.setCvId(10L);
        expired.setFilePath("2/old.pdf");

        when(cvRepository.findPendingPurge(any(OffsetDateTime.class))).thenReturn(List.of(expired));

        int count = service.purgeExpiredFiles(now);

        assertThat(count).isEqualTo(1);
        ArgumentCaptor<OffsetDateTime> cutoffCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(cvRepository).findPendingPurge(cutoffCaptor.capture());
        assertThat(cutoffCaptor.getValue()).isEqualTo(now.minusDays(30));

        verify(cvStorageService).xoa("2/old.pdf");
        assertThat(expired.getFilePurgedAt()).isEqualTo(now);
        assertThat(expired.getUpdatedAt()).isEqualTo(now);
        verify(cvRepository).save(expired);
    }

    @Test
    void skipsMarkingPurgedWhenStorageDeletionFails() {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-09T02:30:00Z");
        Cv failing = new Cv();
        failing.setCvId(11L);
        failing.setFilePath("2/fail.pdf");

        when(cvRepository.findPendingPurge(any(OffsetDateTime.class))).thenReturn(List.of(failing));
        doThrow(new RuntimeException("io error")).when(cvStorageService).xoa("2/fail.pdf");

        int count = service.purgeExpiredFiles(now);

        assertThat(count).isZero();
        assertThat(failing.getFilePurgedAt()).isNull();
        verify(cvRepository, never()).save(failing);
    }
}

