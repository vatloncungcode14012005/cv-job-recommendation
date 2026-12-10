package vn.tuyendung.backend.candidate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;

/**
 * NFR-06 / FR-06 / FR-10 — tải/xem tệp CV thống nhất qua {@code GET /api/v1/cvs/{cvId}/file}:
 * chỉ chủ CV hoặc nhà tuyển dụng thỏa BR-05 mới được truy cập, luôn ghi log truy cập và
 * trả thông điệp MSG-13 khi tệp vật lý đã bị dọn.
 */
@Service
public class CvFileService {

    private static final Logger log = LoggerFactory.getLogger(CvFileService.class);
    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final String DOCX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final String MSG_13 =
            "Ứng viên đã xóa tệp CV này. Hồ sơ ứng tuyển và dữ liệu trích xuất vẫn được giữ.";

    private final CvRepository cvRepository;
    private final CongTyRepository congTyRepository;
    private final HoSoUngTuyenRepository hoSoUngTuyenRepository;
    private final CvStorageService cvStorageService;

    public CvFileService(CvRepository cvRepository,
                         CongTyRepository congTyRepository,
                         HoSoUngTuyenRepository hoSoUngTuyenRepository,
                         CvStorageService cvStorageService) {
        this.cvRepository = cvRepository;
        this.congTyRepository = congTyRepository;
        this.hoSoUngTuyenRepository = hoSoUngTuyenRepository;
        this.cvStorageService = cvStorageService;
    }

    @Transactional(readOnly = true)
    public CvFileData loadFile(Long accountId, VaiTroTaiKhoan role, Long cvId) {
        Cv cv = cvRepository.findByIdWithProfile(cvId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND",
                        "Không tìm thấy CV."));
        HoSoUngVien hoSo = cv.getHoSo();

        if (role == VaiTroTaiKhoan.CANDIDATE) {
            Long ownerAccountId = hoSo != null ? hoSo.getAccountId() : null;
            if (ownerAccountId == null || !ownerAccountId.equals(accountId)) {
                throw new AuthException(HttpStatus.FORBIDDEN, "CV_NOT_OWNED",
                        "CV không thuộc hồ sơ của bạn.");
            }
            if (cv.getDeletedAt() != null || hoSo.getDeletedAt() != null) {
                throw new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND", "Không tìm thấy CV.");
            }
        } else if (role == VaiTroTaiKhoan.EMPLOYER) {
            CongTy company = congTyRepository.findByAccountId(accountId)
                    .orElseThrow(() -> new AuthException(HttpStatus.CONFLICT, "TIN_COMPANY_REQUIRED",
                            "Vui lòng hoàn thiện hồ sơ công ty trước khi xem CV."));
            boolean applied = hoSoUngTuyenRepository.existsForEmployerAndCv(company.getCompanyId(), cvId);
            boolean visibleConfirmed = cv.getDeletedAt() == null
                    && hoSo != null
                    && hoSo.getDeletedAt() == null
                    && Boolean.TRUE.equals(hoSo.getVisibilityFlag())
                    && hoSo.getProfileStatus() == TrangThaiHoSo.CONFIRMED;
            if (!applied && !visibleConfirmed) {
                throw new AuthException(HttpStatus.FORBIDDEN, "PROFILE_HIDDEN",
                        "Ứng viên không chia sẻ hồ sơ.");
            }
        } else {
            throw new AuthException(HttpStatus.FORBIDDEN, "FORBIDDEN_ROLE",
                    "Bạn không có quyền thực hiện thao tác này.");
        }

        if (cv.getFilePurgedAt() != null || cv.getFilePath() == null || cv.getFilePath().isBlank()) {
            throw new AuthException(HttpStatus.NOT_FOUND, "CV_FILE_PURGED", MSG_13);
        }

        byte[] data;
        try {
            data = cvStorageService.doc(cv.getFilePath());
        } catch (RuntimeException exception) {
            log.warn("Không đọc được tệp CV cv_id={}: {}", cvId, exception.getMessage());
            throw new AuthException(HttpStatus.NOT_FOUND, "CV_FILE_PURGED", MSG_13);
        }

        log.info("CV_FILE_ACCESS cvId={} accountId={} role={} ownerProfileId={}",
                cvId, accountId, role, hoSo != null ? hoSo.getProfileId() : null);

        boolean pdf = cv.getFileType() == LoaiTepCv.PDF;
        String fileName = cv.getFileName() == null || cv.getFileName().isBlank()
                ? "cv-" + cv.getCvId() + (pdf ? ".pdf" : ".docx")
                : cv.getFileName();
        return new CvFileData(data, fileName, pdf ? PDF_CONTENT_TYPE : DOCX_CONTENT_TYPE);
    }

    public record CvFileData(byte[] data, String fileName, String contentType) {
    }
}

