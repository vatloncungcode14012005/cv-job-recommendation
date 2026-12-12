package vn.tuyendung.backend.job.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;

/**
 * M27/FR-15 — lưới an toàn cho phân tích tin. Vòng quét định kỳ tìm các tin đã duyệt nhưng
 * chưa có vector (do lần phân tích đầu thất bại, ví dụ ai-service còn đang nạp model) và
 * phân tích lại. Mỗi vòng chỉ xử lý tối đa {@code app.job-analysis.retry-batch-size} tin để
 * không chiếm luồng AI quá lâu.
 */
@Component
@RequiredArgsConstructor
public class JobAnalysisRetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(JobAnalysisRetryScheduler.class);

    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final EmbeddingRepository embeddingRepository;
    private final JobAnalysisService jobAnalysisService;

    @Value("${app.job-analysis.retry-batch-size:5}")
    private int batchSize = 5;

    @Scheduled(
            fixedDelayString = "${app.job-analysis.retry-interval-ms:300000}",
            initialDelayString = "${app.job-analysis.retry-initial-delay-ms:120000}")
    public void phanTichLaiTinThieuVector() {
        int daXuLy = 0;
        for (TinTuyenDung tin : tinTuyenDungRepository.findByStatus(TrangThaiTin.APPROVED)) {
            if (daXuLy >= batchSize) {
                log.info("Đã xử lý {} tin trong vòng quét này, dừng lại chờ vòng sau.", daXuLy);
                break;
            }
            if (embeddingRepository.existsByJobId(tin.getJobId())) {
                continue;
            }
            log.info("Thử lại phân tích tin {} vì chưa có vector.", tin.getJobId());
            jobAnalysisService.analyze(tin.getJobId());
            daXuLy++;
        }
        if (daXuLy > 0) {
            log.info("Vòng quét phân tích lại đã chạy {} tin thiếu vector.", daXuLy);
        }
    }
}
