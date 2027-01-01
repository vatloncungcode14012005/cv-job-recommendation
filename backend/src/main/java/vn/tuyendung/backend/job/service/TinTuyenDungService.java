package vn.tuyendung.backend.job.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.job.dto.TinKyNangRequest;
import vn.tuyendung.backend.job.dto.TinKyNangResponse;
import vn.tuyendung.backend.job.dto.TinTuyenDungListItemResponse;
import vn.tuyendung.backend.job.dto.TinTuyenDungPageResponse;
import vn.tuyendung.backend.job.dto.TinTuyenDungRequest;
import vn.tuyendung.backend.job.dto.TinTuyenDungResponse;
import vn.tuyendung.backend.job.entity.CapBacTin;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.job.entity.TinKyNang;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.recommendation.repository.KetQuaGoiYRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.job.repository.TinKyNangRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;

/**
 * QT-08 / M22–M24: nhà tuyển dụng tạo, sửa, xoá tin ở trạng thái nháp, chọn kỹ năng từ danh mục,
 * gửi duyệt, đóng tin sớm và xem danh sách tin kèm trạng thái + số hồ sơ ứng tuyển.
 * Tin {@code DRAFT} và {@code REJECTED} được sửa; gửi duyệt chuyển
 * {@code DRAFT}/{@code REJECTED} → {@code PENDING}; đóng sớm chuyển {@code APPROVED} → {@code CLOSED}.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class TinTuyenDungService {

    private static final int SIZE_MAC_DINH = 20;
    private static final int SIZE_TOI_DA = 100;

    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final TinKyNangRepository tinKyNangRepository;
    private final CongTyRepository congTyRepository;
    private final TaiKhoanRepository taiKhoanRepository;
    private final KetQuaGoiYRepository ketQuaGoiYRepository;
    private final HoSoUngTuyenRepository hoSoUngTuyenRepository;
    private final JdbcTemplate jdbcTemplate;

    @Transactional
    public TinTuyenDungResponse create(Long accountId, TinTuyenDungRequest request) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        validateIndustry(request.getIndustryId());
        List<TinKyNangRequest> skills = chuanHoaKyNang(request.getSkills());
        validateSalary(request.getSalaryMin(), request.getSalaryMax());
        validateDeadline(request.getDeadline());

        OffsetDateTime now = OffsetDateTime.now();
        TinTuyenDung tin = new TinTuyenDung();
        tin.setCompanyId(company.getCompanyId());
        tin.setStatus(TrangThaiTin.DRAFT);
        tin.setViewCount(0);
        applyRequest(tin, request);
        tin.setCreatedAt(now);
        tin.setUpdatedAt(now);

        TinTuyenDung saved = tinTuyenDungRepository.save(tin);
        luuKyNang(saved.getJobId(), skills, now);
        log.info("Tạo nháp tin job_id={} company_id={}", saved.getJobId(), company.getCompanyId());
        return toResponse(saved);
    }

    @Transactional
    public TinTuyenDungResponse update(Long accountId, Long jobId, TinTuyenDungRequest request) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        TinTuyenDung tin = requireOwnJob(jobId, company.getCompanyId());
        if (!isEditable(tin.getStatus())) {
            throw new AuthException(HttpStatus.CONFLICT, "TIN_NOT_EDITABLE",
                    "Chỉ sửa được tin ở trạng thái nháp hoặc bị từ chối.");
        }

        validateIndustry(request.getIndustryId());
        List<TinKyNangRequest> skills = chuanHoaKyNang(request.getSkills());
        validateSalary(request.getSalaryMin(), request.getSalaryMax());
        validateDeadline(request.getDeadline());

        OffsetDateTime now = OffsetDateTime.now();
        applyRequest(tin, request);
        tin.setUpdatedAt(now);
        TinTuyenDung saved = tinTuyenDungRepository.save(tin);

        tinKyNangRepository.deleteByJobId(jobId);
        luuKyNang(jobId, skills, now);
        log.info("Sửa nháp tin job_id={} company_id={}", jobId, company.getCompanyId());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long accountId, Long jobId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        TinTuyenDung tin = requireOwnJob(jobId, company.getCompanyId());
        if (tin.getStatus() != TrangThaiTin.DRAFT) {
            throw new AuthException(HttpStatus.CONFLICT, "TIN_NOT_EDITABLE",
                    "Chỉ xoá được tin ở trạng thái nháp.");
        }

        // tin_ky_nang có ON DELETE CASCADE nên chỉ cần xoá tin.
        tinTuyenDungRepository.delete(tin);
        log.info("Xoá nháp tin job_id={} company_id={}", jobId, company.getCompanyId());
    }

    /**
     * M23 — gửi duyệt: chỉ nhận tin {@code DRAFT} hoặc {@code REJECTED} (gửi lại sau khi sửa).
     * Kiểm tra trường bắt buộc trên dữ liệu đã lưu, đặc biệt phải có ít nhất một kỹ năng
     * (QT-08 E1) vì tin nháp được phép chưa gắn kỹ năng.
     */
    @Transactional
    public TinTuyenDungResponse submit(Long accountId, Long jobId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        TinTuyenDung tin = requireOwnJob(jobId, company.getCompanyId());

        if (tin.getStatus() != TrangThaiTin.DRAFT && tin.getStatus() != TrangThaiTin.REJECTED) {
            throw new AuthException(HttpStatus.CONFLICT, "TIN_NOT_SUBMITTABLE",
                    "Chỉ gửi duyệt được tin ở trạng thái nháp hoặc bị từ chối.");
        }

        validateRequiredForSubmit(tin, jobId);

        OffsetDateTime now = OffsetDateTime.now();
        tin.setStatus(TrangThaiTin.PENDING);
        tin.setSubmittedAt(now);
        tin.setRejectReason(null);
        tin.setUpdatedAt(now);
        TinTuyenDung saved = tinTuyenDungRepository.save(tin);
        log.info("Gửi duyệt tin job_id={} company_id={}", jobId, company.getCompanyId());
        return toResponse(saved);
    }

    /**
     * M23 — đóng tin sớm: chỉ tin đã duyệt ({@code APPROVED}) mới đóng được (QT-08 bước 5).
     * Tin đã đóng không nhận hồ sơ (M18/M19 kiểm tra trạng thái) và bị loại khỏi gợi ý,
     * nên đánh dấu các gợi ý đã lưu của tin là hết hạn.
     */
    @Transactional
    public TinTuyenDungResponse close(Long accountId, Long jobId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        TinTuyenDung tin = requireOwnJob(jobId, company.getCompanyId());

        if (tin.getStatus() != TrangThaiTin.APPROVED) {
            throw new AuthException(HttpStatus.CONFLICT, "TIN_NOT_CLOSABLE",
                    "Chỉ đóng được tin đã duyệt.");
        }

        OffsetDateTime now = OffsetDateTime.now();
        tin.setStatus(TrangThaiTin.CLOSED);
        tin.setUpdatedAt(now);
        TinTuyenDung saved = tinTuyenDungRepository.save(tin);
        ketQuaGoiYRepository.danhDauCanTinhLaiTheoJob(jobId, now);
        log.info("Đóng sớm tin job_id={} company_id={}", jobId, company.getCompanyId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public TinTuyenDungResponse get(Long accountId, Long jobId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        return toResponse(requireOwnJob(jobId, company.getCompanyId()));
    }

    /**
     * M24 — danh sách tin của công ty thuộc tài khoản, kèm trạng thái và số hồ sơ ứng tuyển
     * (không tính hồ sơ đã rút). Sắp theo số hồ sơ ứng tuyển giảm dần rồi tới lần cập nhật gần nhất;
     * lọc theo trạng thái nếu có.
     */
    @Transactional(readOnly = true)
    public TinTuyenDungPageResponse list(Long accountId, String status, int page, int size) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        TrangThaiTin loc = parseStatusThongKe(status);

        int soTrang = Math.max(page, 0);
        int kichThuoc = size <= 0 ? SIZE_MAC_DINH : Math.min(size, SIZE_TOI_DA);
        Pageable pageable = PageRequest.of(soTrang, kichThuoc);

        Page<TinTuyenDung> ketQua = loc == null
                ? tinTuyenDungRepository.findByCompanyIdOrderByApplicationCountDesc(
                        company.getCompanyId(), pageable)
                : tinTuyenDungRepository.findByCompanyIdAndStatusOrderByApplicationCountDesc(
                        company.getCompanyId(), loc.name(), pageable);

        List<Long> jobIds = ketQua.getContent().stream().map(TinTuyenDung::getJobId).toList();
        Map<Long, Long> soHoSo = hoSoUngTuyenRepository.demHoSoTheoJobIds(jobIds);

        List<TinTuyenDungListItemResponse> items = ketQua.getContent().stream()
                .map(tin -> toListItem(tin, soHoSo.getOrDefault(tin.getJobId(), 0L)))
                .toList();

        return new TinTuyenDungPageResponse(
                items,
                ketQua.getNumber(),
                ketQua.getSize(),
                ketQua.getTotalElements(),
                ketQua.getTotalPages()
        );
    }

    private void applyRequest(TinTuyenDung tin, TinTuyenDungRequest request) {
        tin.setTitle(request.getTitle().trim());
        tin.setDescription(request.getDescription().trim());
        tin.setRequiredSkills(request.getRequiredSkills() == null ? null : request.getRequiredSkills().trim());
        tin.setMinExperience(request.getMinExperience());
        tin.setJobLevel(parseJobLevel(request.getJobLevel()));
        tin.setLocation(request.getLocation().trim());
        tin.setSalaryMin(request.getSalaryMin());
        tin.setSalaryMax(request.getSalaryMax());
        tin.setWorkType(parseWorkType(request.getWorkType()));
        tin.setDeadline(request.getDeadline());
        tin.setIndustryId(request.getIndustryId());
    }

    private void luuKyNang(Long jobId, List<TinKyNangRequest> skills, OffsetDateTime now) {
        if (skills.isEmpty()) {
            return;
        }
        List<TinKyNang> links = new ArrayList<>(skills.size());
        for (TinKyNangRequest skill : skills) {
            TinKyNang link = new TinKyNang(jobId, skill.getCategoryId(), skill.getWeight());
            link.setCreatedAt(now);
            link.setUpdatedAt(now);
            links.add(link);
        }
        tinKyNangRepository.saveAll(links);
    }

    /**
     * Bỏ kỹ năng trùng (giữ lần xuất hiện đầu) và kiểm tất cả {@code categoryId} là
     * {@code danh_muc.type = 'SKILL'} trong một câu query.
     */
    private List<TinKyNangRequest> chuanHoaKyNang(List<TinKyNangRequest> skills) {
        if (skills == null || skills.isEmpty()) {
            return List.of();
        }
        Map<Long, TinKyNangRequest> theoId = new LinkedHashMap<>();
        for (TinKyNangRequest skill : skills) {
            if (skill == null || skill.getCategoryId() == null) {
                throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_SKILL_INVALID",
                        "Vui lòng chọn kỹ năng từ danh mục.");
            }
            theoId.putIfAbsent(skill.getCategoryId(), skill);
        }
        List<Long> ids = List.copyOf(theoId.keySet());

        String placeholders = ids.stream().map(id -> "?").collect(Collectors.joining(", "));
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM danh_muc WHERE type = 'SKILL' AND category_id IN (" + placeholders + ")",
                Integer.class,
                ids.toArray()
        );
        if (count == null || count != ids.size()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_SKILL_INVALID",
                    "Có kỹ năng không tồn tại trong danh mục. Vui lòng chọn lại.");
        }
        return List.copyOf(theoId.values());
    }

    private void validateIndustry(Long industryId) {
        if (industryId == null) {
            return;
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM danh_muc WHERE type = 'INDUSTRY' AND category_id = ?",
                Integer.class,
                industryId
        );
        if (count == null || count == 0) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_INDUSTRY_INVALID",
                    "industryId không hợp lệ (phải là ngành nghề INDUSTRY): " + industryId);
        }
    }

    private void validateSalary(BigDecimal salaryMin, BigDecimal salaryMax) {
        if (salaryMin != null && salaryMax != null && salaryMin.compareTo(salaryMax) > 0) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_SALARY",
                    "Lương tối thiểu không được lớn hơn lương tối đa.");
        }
    }

    private void validateDeadline(LocalDate deadline) {
        if (deadline != null && deadline.isBefore(LocalDate.now())) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_DEADLINE",
                    "Hạn nộp không được ở quá khứ.");
        }
    }

    private TrangThaiTin parseStatusThongKe(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return TrangThaiTin.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_STATUS",
                    "Trạng thái tin không hợp lệ: " + value);
        }
    }

    private TinTuyenDungListItemResponse toListItem(TinTuyenDung tin, long applicationCount) {
        return new TinTuyenDungListItemResponse(
                tin.getJobId(),
                tin.getTitle(),
                tin.getStatus() != null ? tin.getStatus().name() : null,
                tin.getLocation(),
                tin.getWorkType() != null ? tin.getWorkType().name() : null,
                tin.getSalaryMin(),
                tin.getSalaryMax(),
                tin.getDeadline(),
                applicationCount,
                tin.getRejectReason(),
                tin.getSubmittedAt(),
                tin.getApprovedAt(),
                tin.getCreatedAt(),
                tin.getUpdatedAt()
        );
    }

    private boolean isEditable(TrangThaiTin status) {
        return status == TrangThaiTin.DRAFT || status == TrangThaiTin.REJECTED;
    }

    private void validateRequiredForSubmit(TinTuyenDung tin, Long jobId) {
        if (tin.getTitle() == null || tin.getTitle().isBlank()
                || tin.getDescription() == null || tin.getDescription().isBlank()
                || tin.getRequiredSkills() == null || tin.getRequiredSkills().isBlank()
                || tin.getLocation() == null || tin.getLocation().isBlank()
                || tin.getWorkType() == null
                || tin.getIndustryId() == null) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_REQUIRED_FIELDS",
                    "Vui lòng nhập đầy đủ chức danh, mô tả, yêu cầu ứng viên và ít nhất một kỹ năng.");
        }
        if (tinKyNangRepository.countByJobId(jobId) <= 0) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_SKILL_REQUIRED",
                    "Vui lòng nhập chức danh, mô tả và ít nhất một yêu cầu kỹ năng.");
        }
    }

    private TinTuyenDung requireOwnJob(Long jobId, Long companyId) {
        return tinTuyenDungRepository.findByJobIdAndCompanyId(jobId, companyId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));
    }

    private TaiKhoan requireEmployer(Long accountId) {
        TaiKhoan account = taiKhoanRepository.findById(accountId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "AUTH_ACCOUNT_NOT_FOUND",
                        "Không tìm thấy tài khoản."));
        if (account.getRole() != VaiTroTaiKhoan.EMPLOYER) {
            throw new AccessDeniedException("Chỉ tài khoản nhà tuyển dụng được phép quản lý tin tuyển dụng.");
        }
        return account;
    }

    /**
     * Cột {@code company_id} là NOT NULL nên phải có hồ sơ công ty mới tạo được tin (QT-08 E2).
     */
    private CongTy requireCompany(Long accountId) {
        return congTyRepository.findByAccountId(accountId)
                .orElseThrow(() -> new AuthException(HttpStatus.CONFLICT, "TIN_COMPANY_REQUIRED",
                        "Vui lòng hoàn thiện hồ sơ công ty trước khi đăng tin."));
    }

    private CapBacTin parseJobLevel(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = chuanHoaMa(value);
        Optional<CapBacTin> level = switch (normalized) {
            case "INTERN", "THUC_TAP" -> Optional.of(CapBacTin.INTERN);
            case "JUNIOR", "NHAN_VIEN" -> Optional.of(CapBacTin.JUNIOR);
            case "MID", "TRUNG_CAP" -> Optional.of(CapBacTin.MID);
            case "SENIOR", "CAO_CAP" -> Optional.of(CapBacTin.SENIOR);
            case "LEAD", "TRUONG_NHOM" -> Optional.of(CapBacTin.LEAD);
            default -> Optional.empty();
        };
        return level.orElseThrow(() -> new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_JOB_LEVEL",
                "Cấp bậc tin không hợp lệ."));
    }

    private HinhThucLamViec parseWorkType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = chuanHoaMa(value);
        return switch (normalized) {
            case "FULLTIME", "FULL_TIME", "TOAN_THOI_GIAN" -> HinhThucLamViec.FULLTIME;
            case "PARTTIME", "PART_TIME", "BAN_THOI_GIAN" -> HinhThucLamViec.PARTTIME;
            case "REMOTE", "TU_XA" -> HinhThucLamViec.REMOTE;
            case "INTERNSHIP", "THUC_TAP" -> HinhThucLamViec.INTERNSHIP;
            default -> throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_WORK_TYPE",
                    "Hình thức làm việc không hợp lệ.");
        };
    }

    private String chuanHoaMa(String value) {
        return Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
    }

    private TinTuyenDungResponse toResponse(TinTuyenDung tin) {
        List<TinKyNang> links = tinKyNangRepository.findByJobId(tin.getJobId());
        List<TinKyNangResponse> skills = List.of();
        if (!links.isEmpty()) {
            Map<Long, String> names = tenKyNang(links.stream().map(TinKyNang::getCategoryId).toList());
            skills = links.stream()
                    .map(link -> new TinKyNangResponse(
                            link.getCategoryId(),
                            names.get(link.getCategoryId()),
                            link.getWeight()))
                    .toList();
        }
        return new TinTuyenDungResponse(
                tin.getJobId(),
                tin.getCompanyId(),
                tin.getTitle(),
                tin.getDescription(),
                tin.getRequiredSkills(),
                tin.getMinExperience(),
                tin.getJobLevel() != null ? tin.getJobLevel().name() : null,
                tin.getLocation(),
                tin.getSalaryMin(),
                tin.getSalaryMax(),
                tin.getWorkType() != null ? tin.getWorkType().name() : null,
                tin.getDeadline(),
                tin.getStatus() != null ? tin.getStatus().name() : null,
                tin.getRejectReason(),
                tin.getIndustryId(),
                skills,
                tin.getCreatedAt(),
                tin.getUpdatedAt()
        );
    }

    private Map<Long, String> tenKyNang(List<Long> categoryIds) {
        if (categoryIds.isEmpty()) {
            return Map.of();
        }
        String placeholders = categoryIds.stream().map(id -> "?").collect(Collectors.joining(", "));
        Map<Long, String> names = new LinkedHashMap<>();
        jdbcTemplate.query(
                "SELECT category_id, name FROM danh_muc WHERE category_id IN (" + placeholders + ")",
                resultSet -> {
                    names.put(resultSet.getLong(1), resultSet.getString(2));
                },
                categoryIds.toArray()
        );
        return names;
    }
}
