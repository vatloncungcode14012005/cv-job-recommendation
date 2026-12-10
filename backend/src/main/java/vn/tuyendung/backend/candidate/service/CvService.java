package vn.tuyendung.backend.candidate.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.tuyendung.backend.candidate.dto.CvExtractionResponse;
import vn.tuyendung.backend.candidate.dto.CvResponse;
import vn.tuyendung.backend.candidate.dto.EducationResponse;
import vn.tuyendung.backend.candidate.dto.ExperienceResponse;
import vn.tuyendung.backend.candidate.dto.SkillResponse;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.HocVan;
import vn.tuyendung.backend.candidate.entity.KinhNghiem;
import vn.tuyendung.backend.candidate.entity.KyNangUngVien;
import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.candidate.entity.TrangThaiTrichXuat;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.recommendation.repository.KetQuaGoiYRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

@Service
public class CvService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAX_CV_MOI_HO_SO = 5;
    private static final String MSG_INVALID_FILE = "Chỉ nhận tệp PDF hoặc DOCX, dung lượng tối đa 5 MB.";
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] ZIP_MAGIC = {'P', 'K', 3, 4};

    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final CvRepository cvRepository;
    private final CvStorageService cvStorageService;
    private final KyNangUngVienRepository kyNangUngVienRepository;
    private final KinhNghiemRepository kinhNghiemRepository;
    private final HocVanRepository hocVanRepository;
    private final EmbeddingRepository embeddingRepository;
    private final KetQuaGoiYRepository ketQuaGoiYRepository;
    private final ApplicationEventPublisher eventPublisher;

    public CvService(HoSoUngVienRepository hoSoUngVienRepository,
                     CvRepository cvRepository,
                     CvStorageService cvStorageService,
                     KyNangUngVienRepository kyNangUngVienRepository,
                     KinhNghiemRepository kinhNghiemRepository,
                     HocVanRepository hocVanRepository,
                     EmbeddingRepository embeddingRepository,
                     KetQuaGoiYRepository ketQuaGoiYRepository,
                     ApplicationEventPublisher eventPublisher) {
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.cvRepository = cvRepository;
        this.cvStorageService = cvStorageService;
        this.kyNangUngVienRepository = kyNangUngVienRepository;
        this.kinhNghiemRepository = kinhNghiemRepository;
        this.hocVanRepository = hocVanRepository;
        this.embeddingRepository = embeddingRepository;
        this.ketQuaGoiYRepository = ketQuaGoiYRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public CvResponse upload(TaiKhoan account, MultipartFile file) {
        HoSoUngVien hoSo = requireProfile(account);

        if (file == null || file.isEmpty()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "CV_EMPTY_FILE",
                    "Vui lòng chọn tệp CV để tải lên.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "CV_FILE_TOO_LARGE", MSG_INVALID_FILE);
        }

        byte[] data = readBytes(file);
        LoaiTepCv fileType = detectFileType(file.getOriginalFilename(), data);

        Long profileId = hoSo.getProfileId();
        long soCvHienTai = cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(profileId);
        if (soCvHienTai >= MAX_CV_MOI_HO_SO) {
            throw new AuthException(HttpStatus.CONFLICT, "CV_LIMIT_REACHED",
                    "Bạn đã có 5 CV. Hãy xoá bớt trước khi thêm CV mới.");
        }

        String checksum = sha256(data);
        boolean trungChecksum = cvRepository
                .findFirstByHoSoProfileIdAndDeletedAtIsNullAndChecksum(profileId, checksum)
                .isPresent();
        if (trungChecksum) {
            throw new AuthException(HttpStatus.CONFLICT, "CV_DUPLICATE",
                    "Tệp này đã được tải lên trước đó. Bạn có muốn thay bản cũ?");
        }

        String relativePath = cvStorageService.luu(
                profileId, data, fileType == LoaiTepCv.PDF ? "pdf" : "docx");

        OffsetDateTime now = OffsetDateTime.now();
        Cv cv = new Cv();
        cv.setHoSo(hoSo);
        cv.setFileName(tenTepGoc(file.getOriginalFilename(), fileType));
        cv.setFilePath(relativePath);
        cv.setFileType(fileType);
        cv.setFileSizeKb((int) Math.max(1, (data.length + 1023) / 1024));
        cv.setUploadedAt(now);
        cv.setUpdatedAt(now);
        cv.setIsPrimary(soCvHienTai == 0);
        cv.setExtractionStatus(TrangThaiTrichXuat.PENDING);
        cv.setChecksum(checksum);

        Cv saved;
        try {
            saved = cvRepository.save(cv);
        } catch (RuntimeException exception) {
            cvStorageService.xoa(relativePath);
            throw exception;
        }

        // Listener chỉ chạy sau commit (M10), tránh thread bất đồng bộ đọc phải bản ghi chưa lưu.
        eventPublisher.publishEvent(new CvExtractionRequestedEvent(saved.getCvId()));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CvResponse> list(TaiKhoan account) {
        HoSoUngVien hoSo = requireProfile(account);
        return cvRepository.findActiveByProfile(hoSo.getProfileId()).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Xoá mềm CV (QT-03 A1): chỉ đặt {@code deleted_at}, giữ bản ghi và tệp trên đĩa
     * (cột {@code file_purged_at} dành cho tác vụ dọn tệp sau này). Nếu xoá CV chính thì
     * CV còn lại cũ nhất được gán làm CV chính; xoá CV cuối cùng đưa hồ sơ về Chưa có CV.
     */
    @Transactional
    public void delete(TaiKhoan account, Long cvId) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();
        Cv cv = requireCv(profileId, cvId);

        boolean wasPrimary = Boolean.TRUE.equals(cv.getIsPrimary());
        OffsetDateTime now = OffsetDateTime.now();

        cv.setDeletedAt(now);
        cv.setUpdatedAt(now);
        cv.setIsPrimary(false);
        // Ghi ngay để partial unique index uq_cv_primary_active nhả CV chính cũ trước khi gán CV mới.
        cvRepository.saveAndFlush(cv);

        if (cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(profileId) == 0) {
            hoSo.setProfileStatus(TrangThaiHoSo.NO_CV);
            hoSo.setUpdatedAt(now);
            hoSoUngVienRepository.save(hoSo);
            embeddingRepository.deleteByProfileId(profileId);
            ketQuaGoiYRepository.danhDauCanTinhLai(profileId, now);
            return;
        }

        if (wasPrimary) {
            cvRepository.findActiveExcept(profileId, cvId).stream().findFirst().ifPresent(next -> {
                next.setIsPrimary(true);
                next.setUpdatedAt(now);
                cvRepository.save(next);
            });
            ketQuaGoiYRepository.danhDauCanTinhLai(profileId, now);
        }
    }

    /**
     * Đặt CV chính (BR-01). Idempotent khi CV đã là CV chính; CV chính cũ được ghi xuống DB
     * trước để không vi phạm partial unique index theo {@code profile_id}.
     */
    @Transactional
    public CvResponse setPrimary(TaiKhoan account, Long cvId) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();
        Cv cv = requireCv(profileId, cvId);

        if (Boolean.TRUE.equals(cv.getIsPrimary())) {
            return toResponse(cv);
        }

        OffsetDateTime now = OffsetDateTime.now();
        cvRepository.findPrimary(profileId).ifPresent(cu -> {
            cu.setIsPrimary(false);
            cu.setUpdatedAt(now);
            cvRepository.saveAndFlush(cu);
        });

        cv.setIsPrimary(true);
        cv.setUpdatedAt(now);
        Cv saved = cvRepository.save(cv);
        ketQuaGoiYRepository.danhDauCanTinhLai(profileId, now);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public CvExtractionResponse getExtraction(TaiKhoan account, Long cvId) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();
        Cv cv = requireCv(profileId, cvId);
        TrangThaiTrichXuat status = cv.getExtractionStatus();

        if (status == TrangThaiTrichXuat.DONE) {
            List<SkillResponse> skills = kyNangUngVienRepository
                    .findByHoSoProfileIdOrderBySkillNameAsc(profileId).stream()
                    .map(this::toSkillResponse)
                    .toList();
            List<ExperienceResponse> experiences = kinhNghiemRepository
                    .findByHoSoProfileIdOrderByStartDateDescExpIdDesc(profileId).stream()
                    .map(this::toExperienceResponse)
                    .toList();
            List<EducationResponse> educations = hocVanRepository
                    .findByHoSoProfileIdOrderByStartDateDescEduIdDesc(profileId).stream()
                    .map(this::toEducationResponse)
                    .toList();
            return new CvExtractionResponse(
                    cv.getCvId(),
                    status,
                    cv.getExtractedText(),
                    null,
                    null,
                    hoSo.getDesiredPosition(),
                    skills,
                    experiences,
                    educations,
                    cv.getUpdatedAt());
        }

        String errorCode = null;
        String errorMessage = null;
        if (status == TrangThaiTrichXuat.FAILED) {
            errorCode = decodeErrorCode(cv.getExtractedText());
            errorMessage = errorMessageFor(errorCode);
        }

        return new CvExtractionResponse(
                cv.getCvId(),
                status,
                null,
                errorCode,
                errorMessage,
                null,
                List.of(),
                List.of(),
                List.of(),
                cv.getUpdatedAt());
    }

    private String decodeErrorCode(String rawExtractedText) {
        if (rawExtractedText != null && rawExtractedText.startsWith(CvExtractionService.ERROR_PREFIX)) {
            String code = rawExtractedText.substring(CvExtractionService.ERROR_PREFIX.length()).trim();
            if (!code.isEmpty()) {
                return code;
            }
        }
        return "CV_EXTRACT_FAILED";
    }

    private String errorMessageFor(String errorCode) {
        if ("CV_UNSUPPORTED_LANGUAGE".equals(errorCode)) {
            return "CV không thuộc tiếng Việt hoặc tiếng Anh nên chưa hỗ trợ trích xuất.";
        }
        return "Không đọc được văn bản trong CV. Vui lòng nhập tay thông tin.";
    }

    private SkillResponse toSkillResponse(KyNangUngVien entity) {
        return new SkillResponse(
                entity.getSkillId(),
                entity.getSkillName(),
                entity.getLevel() == null ? null : entity.getLevel().intValue(),
                entity.getSource());
    }

    private ExperienceResponse toExperienceResponse(KinhNghiem entity) {
        return new ExperienceResponse(
                entity.getExpId(),
                entity.getTitle(),
                entity.getCompany(),
                entity.getStartDate(),
                entity.getEndDate(),
                entity.getDescription());
    }

    private EducationResponse toEducationResponse(HocVan entity) {
        return new EducationResponse(
                entity.getEduId(),
                entity.getSchool(),
                entity.getMajor(),
                entity.getDegree(),
                entity.getStartDate(),
                entity.getEndDate());
    }

    private HoSoUngVien requireProfile(TaiKhoan account) {
        return hoSoUngVienRepository
                .findByTaiKhoanAccountId(account.getAccountId())
                .orElseThrow(() -> new HoSoNotFoundException(account.getAccountId()));
    }

    /**
     * CV đã xoá mềm hoặc của hồ sơ khác đều trả 404 như nhau (không lộ CV của người khác).
     */
    private Cv requireCv(Long profileId, Long cvId) {
        return cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(cvId, profileId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND",
                        "Không tìm thấy CV."));
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "CV_UNREADABLE_FILE",
                    "Không đọc được tệp tải lên. Vui lòng thử lại.");
        }
    }

    /**
     * Kiểm cả đuôi tệp và magic bytes để chặn tệp đổi đuôi.
     */
    private LoaiTepCv detectFileType(String originalName, byte[] data) {
        if (originalName == null || originalName.isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "CV_INVALID_FILE_TYPE", MSG_INVALID_FILE);
        }
        String name = originalName.toLowerCase(Locale.ROOT);
        if (name.endsWith(".pdf") && batDauBang(data, PDF_MAGIC)) {
            return LoaiTepCv.PDF;
        }
        if (name.endsWith(".docx") && batDauBang(data, ZIP_MAGIC)) {
            return LoaiTepCv.DOCX;
        }
        throw new AuthException(HttpStatus.BAD_REQUEST, "CV_INVALID_FILE_TYPE", MSG_INVALID_FILE);
    }

    private boolean batDauBang(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private String tenTepGoc(String originalName, LoaiTepCv fileType) {
        String name = originalName.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        if (name.isBlank()) {
            name = "cv." + (fileType == LoaiTepCv.PDF ? "pdf" : "docx");
        }
        return name.length() > 255 ? name.substring(0, 255) : name;
    }

    private String sha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(data));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Thiếu thuật toán SHA-256.", exception);
        }
    }

    private CvResponse toResponse(Cv cv) {
        return new CvResponse(
                cv.getCvId(),
                cv.getFileName(),
                cv.getFileType(),
                cv.getFileSizeKb(),
                cv.getIsPrimary(),
                cv.getExtractionStatus(),
                cv.getUploadedAt()
        );
    }
}
