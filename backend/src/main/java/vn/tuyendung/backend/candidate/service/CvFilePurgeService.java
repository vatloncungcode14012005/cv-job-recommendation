package vn.tuyendung.backend.candidate.service;

import java.time.OffsetDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.repository.CvRepository;

/**
 * NFR-06 — tác vụ định kỳ dọn tệp CV vật lý của các CV đã xóa mềm quá 30 ngày.
 * Bản ghi {@code cv} vẫn được giữ lại để bảo toàn toàn vẹn tham chiếu của {@code ho_so_ung_tuyen};
 * cột {@code file_purged_at} đánh dấu tệp không còn trên đĩa (hiển thị MSG-13).
 */
@Service
public class CvFilePurgeService {

    static final int RETENTION_DAYS = 30;
    private static final Logger log = LoggerFactory.getLogger(CvFilePurgeService.class);

    private final CvRepository cvRepository;
    private final CvStorageService cvStorageService;

    public CvFilePurgeService(CvRepository cvRepository, CvStorageService cvStorageService) {
        this.cvRepository = cvRepository;
        this.cvStorageService = cvStorageService;
    }

    @Scheduled(cron = "${app.cv.purge-cron:0 30 2 * * *}")
    @Transactional
    public void purgeExpiredFilesScheduled() {
        int purged = purgeExpiredFiles(OffsetDateTime.now());
        if (purged > 0) {
            log.info("Đã dọn {} tệp CV vật lý quá hạn 30 ngày sau xóa mềm.", purged);
        }
    }

    @Transactional
    public int purgeExpiredFiles(OffsetDateTime now) {
        OffsetDateTime cutoff = now.minusDays(RETENTION_DAYS);
        List<Cv> candidates = cvRepository.findPendingPurge(cutoff);
        if (candidates.isEmpty()) {
            return 0;
        }
        int purged = 0;
        for (Cv cv : candidates) {
            try {
                cvStorageService.xoa(cv.getFilePath());
                cv.setFilePurgedAt(now);
                cv.setUpdatedAt(now);
                cvRepository.save(cv);
                purged++;
            } catch (RuntimeException exception) {
                log.warn("Không thể dọn tệp CV cv_id={}: {}", cv.getCvId(), exception.getMessage());
            }
        }
        return purged;
    }
}

