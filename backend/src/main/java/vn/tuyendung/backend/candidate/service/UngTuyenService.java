package vn.tuyendung.backend.candidate.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.tuyendung.backend.candidate.dto.UngTuyenListItemResponse;
import vn.tuyendung.backend.candidate.dto.UngTuyenRequest;
import vn.tuyendung.backend.candidate.dto.UngTuyenResponse;
import vn.tuyendung.backend.candidate.dto.UngTuyenRutResponse;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.ApplicationListItem;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository.CachedRecommendation;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.recommendation.service.RecommendationScoringService;
import vn.tuyendung.backend.notification.service.ThongBaoService;

/**
 * M18/FR-17, QT-07 bước 2–3 — ứng viên nộp hồ sơ bằng một CV của mình, kèm thư giới thiệu
 * tuỳ chọn; hệ thống chốt điểm và kỹ năng khớp/thiếu tại thời điểm nộp (snapshot) vào
 * {@code ho_so_ung_tuyen} (gọi chấm điểm thật nếu tin chưa có trong cache), tự ghi sự kiện
 * {@code APPLY} vào {@code phan_hoi}, và gửi thông báo IN_APP + EMAIL cho nhà tuyển dụng khi
 * ứng viên rút hồ sơ.
 */
@Service
public class UngTuyenService {

    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final CvRepository cvRepository;
    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final HoSoUngTuyenRepository hoSoUngTuyenRepository;
    private final RecommendationCacheRepository recommendationCacheRepository;
    private final RecommendationScoringService recommendationScoringService;
    private final PhanHoiRepository phanHoiRepository;
    private final ThongBaoService thongBaoService;

    public UngTuyenService(HoSoUngVienRepository hoSoUngVienRepository,
                           CvRepository cvRepository,
                           TinTuyenDungRepository tinTuyenDungRepository,
                           HoSoUngTuyenRepository hoSoUngTuyenRepository,
                           RecommendationCacheRepository recommendationCacheRepository,
                           RecommendationScoringService recommendationScoringService,
                           PhanHoiRepository phanHoiRepository,
                           ThongBaoService thongBaoService) {
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.cvRepository = cvRepository;
        this.tinTuyenDungRepository = tinTuyenDungRepository;
        this.hoSoUngTuyenRepository = hoSoUngTuyenRepository;
        this.recommendationCacheRepository = recommendationCacheRepository;
        this.recommendationScoringService = recommendationScoringService;
        this.phanHoiRepository = phanHoiRepository;
        this.thongBaoService = thongBaoService;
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

        CachedRecommendation snapshot = resolveSnapshot(profileId, tin.getJobId());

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

        phanHoiRepository.insertEvent(profileId, tin.getJobId(), HanhDongPhanHoi.APPLY, now);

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

    private CachedRecommendation resolveSnapshot(Long profileId, Long jobId) {
        return recommendationCacheRepository.findLatestFor(profileId, jobId)
                .or(() -> recommendationScoringService.scoreSingleJob(profileId, jobId)
                        .map(item -> new CachedRecommendation(
                                jobId,
                                item.score(),
                                item.matchedSkills() == null ? List.of() : item.matchedSkills(),
                                item.missingSkills() == null ? List.of() : item.missingSkills())))
                .orElse(null);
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
     * Khi rút thành công sẽ gửi thông báo IN_APP + EMAIL cho Nhà tuyển dụng.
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
        thongBaoService.thongBaoUngVienRutHoSo(applicationId);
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
