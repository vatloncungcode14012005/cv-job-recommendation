package vn.tuyendung.backend.auth.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.tuyendung.backend.auth.dto.UngTuyenListItemResponse;
import vn.tuyendung.backend.auth.dto.UngTuyenRequest;
import vn.tuyendung.backend.auth.dto.UngTuyenResponse;
import vn.tuyendung.backend.auth.dto.UngTuyenRutResponse;
import vn.tuyendung.backend.auth.entity.Cv;
import vn.tuyendung.backend.auth.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TinTuyenDung;
import vn.tuyendung.backend.auth.entity.TrangThaiTin;
import vn.tuyendung.backend.auth.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.CvRepository;
import vn.tuyendung.backend.auth.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.auth.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.auth.repository.HoSoUngTuyenRepository.ApplicationListItem;
import vn.tuyendung.backend.auth.repository.RecommendationCacheRepository;
import vn.tuyendung.backend.auth.repository.RecommendationCacheRepository.CachedRecommendation;
import vn.tuyendung.backend.auth.repository.TinTuyenDungRepository;

/**
 * M18/FR-17, QT-07 bước 2–3 — ứng viên nộp hồ sơ bằng một CV của mình, kèm thư giới thiệu
 * tuỳ chọn; hệ thống chốt điểm và kỹ năng khớp/thiếu tại thời điểm nộp (snapshot) vào
 * {@code ho_so_ung_tuyen}. M19 chặn nộp trùng (BR-08) và chỉ cho ứng tuyển tin đã duyệt
 * còn hạn (QT-07 E1/E2). M20 xem danh sách hồ sơ đã nộp kèm trạng thái và rút hồ sơ.
 */
@Service
public class UngTuyenService {

    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final CvRepository cvRepository;
    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final HoSoUngTuyenRepository hoSoUngTuyenRepository;
    private final RecommendationCacheRepository recommendationCacheRepository;

    public UngTuyenService(HoSoUngVienRepository hoSoUngVienRepository,
                           CvRepository cvRepository,
                           TinTuyenDungRepository tinTuyenDungRepository,
                           HoSoUngTuyenRepository hoSoUngTuyenRepository,
                           RecommendationCacheRepository recommendationCacheRepository) {
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.cvRepository = cvRepository;
        this.tinTuyenDungRepository = tinTuyenDungRepository;
        this.hoSoUngTuyenRepository = hoSoUngTuyenRepository;
        this.recommendationCacheRepository = recommendationCacheRepository;
    }

    @Transactional
    public UngTuyenResponse apply(TaiKhoan account, UngTuyenRequest request) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();

        TinTuyenDung tin = tinTuyenDungRepository.findById(request.jobId())
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));

        // QT-07 E2/BR-04: chỉ tin đã duyệt và còn hạn mới nhận hồ sơ.
        if (tin.getStatus() != TrangThaiTin.APPROVED || daHetHan(tin)) {
            throw new AuthException(HttpStatus.CONFLICT, "TIN_NOT_OPEN",
                    "Tin đã đóng nên không thể ứng tuyển.");
        }

        // QT-07 E1/BR-08: mỗi ứng viên chỉ có một đơn còn hiệu lực cho mỗi tin.
        if (hoSoUngTuyenRepository.existsActiveApplication(tin.getJobId(), profileId)) {
            throw new AuthException(HttpStatus.CONFLICT, "UNG_TUYEN_ALREADY_APPLIED",
                    "Bạn đã ứng tuyển tin này.");
        }

        // CV đã xoá mềm hoặc của hồ sơ khác đều trả 404 như nhau (không lộ CV của người khác).
        Cv cv = cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(request.cvId(), profileId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND",
                        "Không tìm thấy CV."));

        CachedRecommendation snapshot = recommendationCacheRepository
                .findLatestFor(profileId, tin.getJobId())
                .orElse(null);

        String coverLetter = trimOrNull(request.coverLetter());
        OffsetDateTime now = OffsetDateTime.now();
        Long applicationId;
        try {
            applicationId = hoSoUngTuyenRepository.insertApplication(
                    tin.getJobId(),
                    profileId,
                    cv.getCvId(),
                    coverLetter,
                    snapshot == null ? null : snapshot.score(),
                    snapshot == null ? List.of() : snapshot.matchedSkills(),
                    snapshot == null ? List.of() : snapshot.missingSkills(),
                    now);
        } catch (DataIntegrityViolationException exception) {
            // Hai request nộp song song: partial unique index uq_ho_so_ung_tuyen_active chặn request sau.
            throw new AuthException(HttpStatus.CONFLICT, "UNG_TUYEN_ALREADY_APPLIED",
                    "Bạn đã ứng tuyển tin này.");
        }

        return new UngTuyenResponse(
                applicationId,
                tin.getJobId(),
                cv.getCvId(),
                coverLetter,
                TrangThaiUngTuyen.SUBMITTED,
                now,
                snapshot == null ? null : snapshot.score(),
                snapshot == null ? List.of() : snapshot.matchedSkills(),
                snapshot == null ? List.of() : snapshot.missingSkills());
    }

    @Transactional(readOnly = true)
    public List<UngTuyenListItemResponse> list(TaiKhoan account) {
        HoSoUngVien hoSo = requireProfile(account);
        return hoSoUngTuyenRepository.findByProfileId(hoSo.getProfileId()).stream()
                .map(UngTuyenService::toListItem)
                .toList();
    }

    /**
     * Rút hồ sơ (QT-07 bước 2). Chỉ rút được khi hồ sơ còn đang xử lý; hồ sơ đã kết thúc
     * (Đã nhận, Từ chối, Đã rút) trả 409 và giao diện đã ẩn nút từ {@code canWithdraw}.
     */
    @Transactional
    public UngTuyenRutResponse withdraw(TaiKhoan account, Long applicationId) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();

        TrangThaiUngTuyen status = hoSoUngTuyenRepository.findStatus(applicationId, profileId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "UNG_TUYEN_NOT_FOUND",
                        "Không tìm thấy hồ sơ ứng tuyển."));

        if (!coTheRut(status)) {
            throw new AuthException(HttpStatus.CONFLICT, "UNG_TUYEN_NOT_WITHDRAWABLE",
                    "Hồ sơ đã kết thúc nên không thể rút.");
        }

        OffsetDateTime now = OffsetDateTime.now();
        if (hoSoUngTuyenRepository.withdraw(applicationId, profileId, now) == 0) {
            // Hồ sơ vừa đổi trạng thái bởi request khác giữa lúc đọc và lúc ghi.
            throw new AuthException(HttpStatus.CONFLICT, "UNG_TUYEN_NOT_WITHDRAWABLE",
                    "Hồ sơ đã kết thúc nên không thể rút.");
        }
        return new UngTuyenRutResponse(applicationId, TrangThaiUngTuyen.WITHDRAWN, now);
    }

    static boolean coTheRut(TrangThaiUngTuyen status) {
        return status == TrangThaiUngTuyen.SUBMITTED
                || status == TrangThaiUngTuyen.VIEWED
                || status == TrangThaiUngTuyen.INTERVIEW;
    }

    private static UngTuyenListItemResponse toListItem(ApplicationListItem item) {
        return new UngTuyenListItemResponse(
                item.applicationId(),
                item.jobId(),
                item.jobTitle(),
                item.company(),
                item.location(),
                item.status(),
                item.appliedAt(),
                item.matchScore(),
                coTheRut(item.status()));
    }

    private HoSoUngVien requireProfile(TaiKhoan account) {
        return hoSoUngVienRepository
                .findByTaiKhoanAccountId(account.getAccountId())
                .orElseThrow(() -> new HoSoNotFoundException(account.getAccountId()));
    }

    /** Tin quá hạn nộp; tin không đặt hạn được coi là còn mở (hạn mặc định do M26 đặt khi duyệt). */
    private boolean daHetHan(TinTuyenDung tin) {
        return tin.getDeadline() != null && tin.getDeadline().isBefore(LocalDate.now());
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
