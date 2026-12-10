package vn.tuyendung.backend.job.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.recommendation.repository.KetQuaGoiYRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;

/**
 * M41 / QT-15 (FR-14, BR-07) — tác vụ định kỳ mỗi giờ tự đóng các tin đã duyệt đã quá hạn nộp.
 * Tin bị đóng không còn nhận hồ sơ và bị loại khỏi gợi ý; để đạt điều kiện sau, cache
 * {@code ket_qua_goi_y} của các tin vừa đóng được đánh dấu hết hạn nên lần xem gợi ý tiếp theo
 * sẽ tính lại và không trả về tin đã đóng. Chạy trong một transaction: đóng tin và hết hạn cache
 * cùng commit.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AutoCloseJobService {

    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final KetQuaGoiYRepository ketQuaGoiYRepository;

    /**
     * Điểm vào của lịch chạy (mặc định mỗi giờ, cấu hình qua {@code app.jobs.auto-close-cron}).
     */
    @Scheduled(cron = "${app.jobs.auto-close-cron:0 0 * * * *}")
    @Transactional
    public void dongTinHetHanDinhKy() {
        int soTin = xuLyHetHan(LocalDate.now(), OffsetDateTime.now());
        if (soTin > 0) {
            log.info("M41 tự động đóng {} tin đã duyệt quá hạn nộp", soTin);
        }
    }

    /**
     * Đóng các tin đã duyệt có {@code deadline < today} và đánh dấu cache gợi ý của chúng hết
     * hạn. Trả về số tin đã đóng; không làm gì khi không có tin hết hạn.
     */
    @Transactional
    public int xuLyHetHan(LocalDate today, OffsetDateTime now) {
        List<Long> jobIds = tinTuyenDungRepository.findHetHanJobIds(TrangThaiTin.APPROVED, today);
        if (jobIds.isEmpty()) {
            return 0;
        }
        int soTin = tinTuyenDungRepository.dongTinHetHan(
                TrangThaiTin.APPROVED, TrangThaiTin.CLOSED, today, now);
        ketQuaGoiYRepository.danhDauCanTinhLaiTheoJobs(jobIds, now);
        return soTin;
    }
}
