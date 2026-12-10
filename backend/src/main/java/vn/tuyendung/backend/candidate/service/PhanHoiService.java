package vn.tuyendung.backend.candidate.service;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.tuyendung.backend.candidate.dto.PhanHoiRequest;
import vn.tuyendung.backend.candidate.dto.PhanHoiResponse;
import vn.tuyendung.backend.candidate.dto.SavedJobListItemResponse;
import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository.SavedJobRow;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;

/**
 * M34/FR-25, QT-12 bước 1–2 — ứng viên ghi nhận hành động phản hồi
 * {@code VIEW}/{@code SAVE}/{@code UNSAVE}/{@code APPLY}/{@code SKIP} trên một tin.
 * Mỗi lần bấm ghi thêm một dòng vào {@code phan_hoi}; trạng thái "đang lưu" được suy ra từ
 * sự kiện gần nhất khi hiển thị Việc làm đã lưu (M35).
 */
@Service
public class PhanHoiService {

    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final PhanHoiRepository phanHoiRepository;

    public PhanHoiService(HoSoUngVienRepository hoSoUngVienRepository,
                          TinTuyenDungRepository tinTuyenDungRepository,
                          PhanHoiRepository phanHoiRepository) {
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.tinTuyenDungRepository = tinTuyenDungRepository;
        this.phanHoiRepository = phanHoiRepository;
    }

    @Transactional
    public PhanHoiResponse record(TaiKhoan account, PhanHoiRequest request) {
        HoSoUngVien hoSo = hoSoUngVienRepository.findByTaiKhoanAccountId(account.getAccountId())
                .orElseThrow(() -> new HoSoNotFoundException(account.getAccountId()));

        // Chỉ ghi nhận phản hồi cho tin có thật; tin của người khác vẫn hợp lệ vì ứng viên
        // có thể xem/lưu tin công khai của bất kỳ nhà tuyển dụng nào (QT-05, QT-12).
        if (!tinTuyenDungRepository.existsById(request.jobId())) {
            throw new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                    "Không tìm thấy tin tuyển dụng.");
        }

        OffsetDateTime now = OffsetDateTime.now();
        Long feedbackId = phanHoiRepository.insertEvent(
                hoSo.getProfileId(), request.jobId(), request.action(), now);
        return new PhanHoiResponse(feedbackId, request.jobId(), request.action(), now);
    }

    @Transactional
    public PhanHoiResponse saveJob(TaiKhoan account, Long jobId) {
        return record(account, new PhanHoiRequest(jobId, HanhDongPhanHoi.SAVE));
    }

    @Transactional
    public void unsaveJob(TaiKhoan account, Long jobId) {
        record(account, new PhanHoiRequest(jobId, HanhDongPhanHoi.UNSAVE));
    }

    /** M35/QT-12 bước 3 — danh sách việc làm đang lưu, mới lưu trước. */
    @Transactional(readOnly = true)
    public List<SavedJobListItemResponse> listSaved(TaiKhoan account) {
        HoSoUngVien hoSo = hoSoUngVienRepository.findByTaiKhoanAccountId(account.getAccountId())
                .orElseThrow(() -> new HoSoNotFoundException(account.getAccountId()));
        return phanHoiRepository.findSavedJobs(hoSo.getProfileId()).stream()
                .map(PhanHoiService::toSavedItem)
                .toList();
    }

    private static SavedJobListItemResponse toSavedItem(SavedJobRow row) {
        return new SavedJobListItemResponse(
                row.jobId(),
                row.title(),
                row.companyName(),
                row.companyLogoUrl(),
                row.location(),
                row.workType(),
                row.salaryMin(),
                row.salaryMax(),
                row.deadline(),
                row.industryId(),
                row.industryName(),
                row.savedAt(),
                row.open());
    }
}
