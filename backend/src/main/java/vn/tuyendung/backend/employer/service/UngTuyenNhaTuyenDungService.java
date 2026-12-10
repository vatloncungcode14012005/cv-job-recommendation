package vn.tuyendung.backend.employer.service;

import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.employer.dto.CapNhatTrangThaiUngTuyenRequest;
import vn.tuyendung.backend.employer.dto.CapNhatTrangThaiUngTuyenResponse;
import vn.tuyendung.backend.candidate.dto.EducationResponse;
import vn.tuyendung.backend.candidate.dto.ExperienceResponse;
import vn.tuyendung.backend.candidate.dto.SkillResponse;
import vn.tuyendung.backend.employer.dto.UngVienHoSoChiTietResponse;
import vn.tuyendung.backend.employer.dto.UngVienUngTuyenListItemResponse;
import vn.tuyendung.backend.employer.dto.UngVienUngTuyenPageResponse;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.EmployerApplicationDetailRow;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.StatusUpdateRow;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.candidate.service.CvStorageService;
import vn.tuyendung.backend.notification.service.ThongBaoService;

/**
 * QT-10 / M28–M31: nhà tuyển dụng xem danh sách hồ sơ ứng tuyển của tin mình đăng (sắp giảm dần
 * theo điểm phù hợp đã chốt lúc ứng viên nộp), mở chi tiết hồ sơ/CV ứng viên, đánh dấu Đã xem,
 * cập nhật trạng thái kèm ghi chú theo ma trận Bảng 5.20 và gửi thông báo cho ứng viên.
 * Hồ sơ đã rút không hiện trong danh sách, khớp con số "số hồ sơ" ở M24 vì đã rút là trạng thái
 * kết thúc (QT-07).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class UngTuyenNhaTuyenDungService {

    private static final int SIZE_MAC_DINH = 20;
    private static final int SIZE_TOI_DA = 100;
    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final String DOCX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    /**
     * M30 — ma trận chuyển trạng thái Bảng 5.20 đúng phần nhà tuyển dụng được thực hiện
     * (`WITHDRAWN` là quyền của ứng viên, M20; `SUBMITTED` không phải trạng thái đích).
     * Trạng thái kết thúc (`REJECTED`, `HIRED`, `WITHDRAWN`) không có khoá nên mọi cập nhật
     * tiếp theo đều bị từ chối.
     */
    private static final Map<TrangThaiUngTuyen, Set<TrangThaiUngTuyen>> CHUYEN_TRANG_THAI_HOP_LE = Map.of(
            TrangThaiUngTuyen.SUBMITTED, EnumSet.of(
                    TrangThaiUngTuyen.VIEWED, TrangThaiUngTuyen.REJECTED),
            TrangThaiUngTuyen.VIEWED, EnumSet.of(
                    TrangThaiUngTuyen.INTERVIEW, TrangThaiUngTuyen.REJECTED),
            TrangThaiUngTuyen.INTERVIEW, EnumSet.of(
                    TrangThaiUngTuyen.HIRED, TrangThaiUngTuyen.REJECTED));

    private static final String LOI_CHUYEN_TRANG_THAI =
            "Không thể chuyển sang trạng thái này.";

    private final TaiKhoanRepository taiKhoanRepository;
    private final CongTyRepository congTyRepository;
    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final HoSoUngTuyenRepository hoSoUngTuyenRepository;
    private final KyNangUngVienRepository kyNangUngVienRepository;
    private final KinhNghiemRepository kinhNghiemRepository;
    private final HocVanRepository hocVanRepository;
    private final CvStorageService cvStorageService;
    private final ThongBaoService thongBaoService;

    @Transactional(readOnly = true)
    public UngVienUngTuyenPageResponse list(Long accountId, Long jobId, int page, int size) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        requireOwnJob(jobId, company.getCompanyId());

        int soTrang = Math.max(page, 0);
        int kichThuoc = size <= 0 ? SIZE_MAC_DINH : Math.min(size, SIZE_TOI_DA);
        long offset = (long) soTrang * kichThuoc;

        long total = hoSoUngTuyenRepository.countForEmployer(jobId);
        List<UngVienUngTuyenListItemResponse> items = total == 0
                ? List.of()
                : hoSoUngTuyenRepository.findForEmployer(jobId, kichThuoc, offset).stream()
                        .map(row -> new UngVienUngTuyenListItemResponse(
                                row.applicationId(),
                                row.profileId(),
                                row.fullName(),
                                row.desiredPosition(),
                                row.status(),
                                row.appliedAt(),
                                row.matchScore()))
                        .toList();

        int totalPages = (int) ((total + kichThuoc - 1) / kichThuoc);
        return new UngVienUngTuyenPageResponse(items, soTrang, kichThuoc, total, totalPages);
    }

    /**
     * M29 / QT-10 bước 2 — chi tiết hồ sơ ứng viên đã ứng tuyển vào tin của nhà tuyển dụng.
     * BR-05: ứng viên đã ứng tuyển vào tin của mình nên nhà tuyển dụng được xem hồ sơ/CV, không
     * phụ thuộc cờ hiển thị hồ sơ (luồng QT-10 cho phép khi "đã ứng tuyển **hoặc** bật hiển thị").
     * Mở hồ sơ đang `SUBMITTED` chuyển sang `VIEWED` (Đã xem) — câu lệnh cập nhật có điều kiện
     * trạng thái nên mở lại hồ sơ không sinh lỗi trigger và không ghi đè thay đổi khác.
     */
    @Transactional
    public UngVienHoSoChiTietResponse detail(Long accountId, Long jobId, Long applicationId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        requireOwnJob(jobId, company.getCompanyId());

        EmployerApplicationDetailRow row = requireApplication(applicationId, jobId);
        TrangThaiUngTuyen status = row.status();
        if (status == TrangThaiUngTuyen.SUBMITTED) {
            OffsetDateTime now = OffsetDateTime.now();
            if (hoSoUngTuyenRepository.markViewed(applicationId, now) > 0) {
                status = TrangThaiUngTuyen.VIEWED;
                log.info("Hồ sơ application_id={} chuyển Đã xem (account_id={}, job_id={})",
                        applicationId, accountId, jobId);
            }
        }

        Long profileId = row.profileId();
        return new UngVienHoSoChiTietResponse(
                row.applicationId(),
                row.jobId(),
                status,
                row.appliedAt(),
                row.matchScore(),
                row.matchedSkills(),
                row.missingSkills(),
                row.coverLetter(),
                row.note(),
                new UngVienHoSoChiTietResponse.CandidateInfo(
                        profileId,
                        row.fullName(),
                        row.email(),
                        row.phone(),
                        row.location(),
                        row.desiredPosition(),
                        row.desiredSalaryMin(),
                        row.desiredSalaryMax(),
                        row.workType()),
                row.cvId() == null
                        ? null
                        : new UngVienHoSoChiTietResponse.CvInfo(
                                row.cvId(),
                                row.cvFileName(),
                                row.cvFileType(),
                                row.cvFileSizeKb(),
                                row.cvUploadedAt(),
                                row.cvExtractionStatus(),
                                row.cvFilePath() != null
                                        && !row.cvFilePath().isBlank()
                                        && row.cvFilePurgedAt() == null),
                kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(profileId).stream()
                        .map(skill -> new SkillResponse(
                                skill.getSkillId(),
                                skill.getSkillName(),
                                skill.getLevel() == null ? null : skill.getLevel().intValue(),
                                skill.getSource()))
                        .toList(),
                kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(profileId).stream()
                        .map(experience -> new ExperienceResponse(
                                experience.getExpId(),
                                experience.getTitle(),
                                experience.getCompany(),
                                experience.getStartDate(),
                                experience.getEndDate(),
                                experience.getDescription()))
                        .toList(),
                hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(profileId).stream()
                        .map(education -> new EducationResponse(
                                education.getEduId(),
                                education.getSchool(),
                                education.getMajor(),
                                education.getDegree(),
                                education.getStartDate(),
                                education.getEndDate()))
                        .toList());
    }

    /**
     * M30 / QT-10 bước 3 — nhà tuyển dụng đổi trạng thái hồ sơ (Mời phỏng vấn/Từ chối/Đã nhận)
     * kèm ghi chú. Chỉ nhận bước chuyển có trong Bảng 5.20 và do nhà tuyển dụng thực hiện;
     * bước chuyển sai hoặc hồ sơ đã ở trạng thái kết thúc trả 409 `UNG_TUYEN_INVALID_STATUS`
     * (QT-10 E1). Ghi chú trống thì giữ ghi chú cũ. Hai request đổi trạng thái song song chỉ
     * một request thắng, request còn lại cũng nhận 409 nhờ cập nhật có điều kiện trạng thái.
     * M31: sau khi ghi trạng thái, gửi thông báo trong hệ thống + email cho ứng viên
     * (`ThongBaoService`, QT-10 bước 4/FR-26).
     */
    @Transactional
    public CapNhatTrangThaiUngTuyenResponse updateStatus(Long accountId,
                                                         Long jobId,
                                                         Long applicationId,
                                                         CapNhatTrangThaiUngTuyenRequest request) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        requireOwnJob(jobId, company.getCompanyId());

        TrangThaiUngTuyen hienTai = requireApplicationStatus(applicationId, jobId);
        TrangThaiUngTuyen moi = request.status();
        if (!CHUYEN_TRANG_THAI_HOP_LE.getOrDefault(hienTai, Set.of()).contains(moi)) {
            throw new AuthException(HttpStatus.CONFLICT, "UNG_TUYEN_INVALID_STATUS",
                    LOI_CHUYEN_TRANG_THAI);
        }

        String ghiChu = normalizeNote(request.note());
        OffsetDateTime now = OffsetDateTime.now();
        StatusUpdateRow row = hoSoUngTuyenRepository
                .updateStatus(applicationId, jobId, hienTai, moi, ghiChu, now)
                .orElseThrow(() -> new AuthException(HttpStatus.CONFLICT, "UNG_TUYEN_INVALID_STATUS",
                        LOI_CHUYEN_TRANG_THAI));
        log.info("Hồ sơ application_id={} chuyển {} → {} (account_id={}, job_id={})",
                applicationId, hienTai, row.status(), accountId, jobId);
        thongBaoService.thongBaoDoiTrangThai(applicationId, row.status(), row.note());

        return new CapNhatTrangThaiUngTuyenResponse(
                applicationId, row.status(), row.note(), row.updatedAt());
    }

    /**
     * Bảng 5.41 — đánh dấu đã xem hồ sơ ({@code SUBMITTED → VIEWED}). Idempotent nếu đã VIEWED.
     */
    @Transactional
    public CapNhatTrangThaiUngTuyenResponse markViewed(Long accountId, Long jobId, Long applicationId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        requireOwnJob(jobId, company.getCompanyId());

        EmployerApplicationDetailRow row = requireApplication(applicationId, jobId);
        TrangThaiUngTuyen status = row.status();
        OffsetDateTime now = OffsetDateTime.now();
        if (status == TrangThaiUngTuyen.SUBMITTED) {
            if (hoSoUngTuyenRepository.markViewed(applicationId, now) > 0) {
                status = TrangThaiUngTuyen.VIEWED;
                thongBaoService.thongBaoDoiTrangThai(applicationId, TrangThaiUngTuyen.VIEWED, null);
            } else {
                status = requireApplicationStatus(applicationId, jobId);
            }
        }
        return new CapNhatTrangThaiUngTuyenResponse(applicationId, status, row.note(), now);
    }

    /**
     * M29 — tải CV ứng viên đã dùng để ứng tuyển vào tin của nhà tuyển dụng (BR-05).
     * Hồ sơ không tham chiếu CV hoặc tệp đã bị dọn khỏi đĩa trả 404 `CV_NOT_FOUND`.
     */
    @Transactional(readOnly = true)
    public CvFile cvFile(Long accountId, Long jobId, Long applicationId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        requireOwnJob(jobId, company.getCompanyId());

        EmployerApplicationDetailRow row = requireApplication(applicationId, jobId);
        if (row.cvId() == null || row.cvFilePath() == null || row.cvFilePath().isBlank()) {
            throw new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND",
                    "Hồ sơ ứng tuyển không có tệp CV.");
        }
        byte[] data;
        try {
            data = cvStorageService.doc(row.cvFilePath());
        } catch (RuntimeException exception) {
            log.warn("Không đọc được tệp CV cv_id={} của application_id={}: {}",
                    row.cvId(), applicationId, exception.toString());
            throw new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND",
                    "Không tìm thấy tệp CV của ứng viên.");
        }
        String fileName = row.cvFileName() == null || row.cvFileName().isBlank()
                ? "cv-" + row.cvId() + (LoaiTepCv.PDF.name().equals(row.cvFileType()) ? ".pdf" : ".docx")
                : row.cvFileName();
        String contentType = LoaiTepCv.PDF.name().equals(row.cvFileType())
                ? PDF_CONTENT_TYPE
                : DOCX_CONTENT_TYPE;
        return new CvFile(data, fileName, contentType);
    }

    /**
     * M30 — hồ sơ phải tồn tại và thuộc đúng tin; hồ sơ đã rút coi như không còn để xử lý (404).
     */
    private TrangThaiUngTuyen requireApplicationStatus(Long applicationId, Long jobId) {
        TrangThaiUngTuyen status = hoSoUngTuyenRepository
                .findStatusForEmployer(applicationId, jobId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "UNG_TUYEN_NOT_FOUND",
                        "Không tìm thấy hồ sơ ứng tuyển."));
        if (status == TrangThaiUngTuyen.WITHDRAWN) {
            throw new AuthException(HttpStatus.NOT_FOUND, "UNG_TUYEN_NOT_FOUND",
                    "Không tìm thấy hồ sơ ứng tuyển.");
        }
        return status;
    }

    /** Ghi chú rỗng/khoảng trắng coi như không nhập, giữ nguyên ghi chú cũ trong DB. */
    private static String normalizeNote(String note) {
        if (note == null) {
            return null;
        }
        String trimmed = note.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Hồ sơ phải tồn tại, thuộc đúng tin và chưa bị ứng viên rút — đã rút là trạng thái kết thúc
     * nên không còn trong danh sách xử lý (khớp M28). Sai điều kiện đều trả 404 để không lộ dữ liệu.
     */
    private EmployerApplicationDetailRow requireApplication(Long applicationId, Long jobId) {
        EmployerApplicationDetailRow row = hoSoUngTuyenRepository
                .findDetailForEmployer(applicationId, jobId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "UNG_TUYEN_NOT_FOUND",
                        "Không tìm thấy hồ sơ ứng tuyển."));
        if (row.status() == TrangThaiUngTuyen.WITHDRAWN) {
            throw new AuthException(HttpStatus.NOT_FOUND, "UNG_TUYEN_NOT_FOUND",
                    "Không tìm thấy hồ sơ ứng tuyển.");
        }
        return row;
    }

    private TaiKhoan requireEmployer(Long accountId) {
        TaiKhoan account = taiKhoanRepository.findById(accountId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "AUTH_ACCOUNT_NOT_FOUND",
                        "Không tìm thấy tài khoản."));
        if (account.getRole() != VaiTroTaiKhoan.EMPLOYER) {
            throw new AccessDeniedException("Chỉ tài khoản nhà tuyển dụng được phép xử lý hồ sơ ứng tuyển.");
        }
        return account;
    }

    private CongTy requireCompany(Long accountId) {
        return congTyRepository.findByAccountId(accountId)
                .orElseThrow(() -> new AuthException(HttpStatus.CONFLICT, "TIN_COMPANY_REQUIRED",
                        "Vui lòng hoàn thiện hồ sơ công ty trước khi xử lý hồ sơ ứng tuyển."));
    }

    /**
     * Tin phải thuộc công ty của tài khoản; tin của người khác trả 404 để không lộ sự tồn tại
     * của tin (QT-10 E3, cùng quy ước với M22–M24).
     */
    private void requireOwnJob(Long jobId, Long companyId) {
        tinTuyenDungRepository.findByJobIdAndCompanyId(jobId, companyId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));
    }

    /** Tệp CV kèm tên tệp và kiểu nội dung để controller đặt header tải xuống. */
    public record CvFile(byte[] data, String fileName, String contentType) {
    }
}
