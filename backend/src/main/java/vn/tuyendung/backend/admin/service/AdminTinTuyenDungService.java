package vn.tuyendung.backend.admin.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.admin.dto.AdminTinDecisionResponse;
import vn.tuyendung.backend.admin.dto.AdminTinDetailResponse;
import vn.tuyendung.backend.admin.dto.AdminTinPendingListItemResponse;
import vn.tuyendung.backend.admin.dto.AdminTinPendingPageResponse;
import vn.tuyendung.backend.job.dto.TinKyNangResponse;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.job.entity.TinKyNang;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.job.repository.TinKyNangRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.job.service.JobAnalysisRequestedEvent;

/**
 * QT-09 / M25: quản trị viên xem danh sách tin {@code PENDING} (sắp theo ngày gửi tăng dần)
 * và mở toàn văn một tin trước khi duyệt/từ chối (duyệt và từ chối thuộc M26).
 * Xem toàn văn không giới hạn trạng thái để quản trị viên còn tra cứu được tin đã xử lý.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AdminTinTuyenDungService {

    private static final int SIZE_MAC_DINH = 20;
    private static final int SIZE_TOI_DA = 100;
    private static final int SO_NGAY_HAN_NOP_MAC_DINH = 30;
    static final String TRANG_THAI_PHAN_TICH_QUEUED = "QUEUED";

    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final TinKyNangRepository tinKyNangRepository;
    private final CongTyRepository congTyRepository;
    private final JdbcTemplate jdbcTemplate;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Transactional(readOnly = true)
    public AdminTinPendingPageResponse listPending(int page, int size) {
        return list(TrangThaiTin.PENDING, page, size);
    }

    @Transactional(readOnly = true)
    public AdminTinPendingPageResponse list(TrangThaiTin status, int page, int size) {
        int soTrang = Math.max(page, 0);
        int kichThuoc = size <= 0 ? SIZE_MAC_DINH : Math.min(size, SIZE_TOI_DA);
        Pageable pageable = PageRequest.of(soTrang, kichThuoc);
        TrangThaiTin targetStatus = status == null ? TrangThaiTin.PENDING : status;

        Page<TinTuyenDung> ketQua = tinTuyenDungRepository
                .findByStatusOrderBySubmittedAtAscJobIdAsc(targetStatus, pageable);

        Map<Long, String> tenCongTy = tenCongTy(ketQua.getContent());
        Map<Long, String> tenNganh = tenNganh(ketQua.getContent());

        List<AdminTinPendingListItemResponse> items = ketQua.getContent().stream()
                .map(tin -> new AdminTinPendingListItemResponse(
                        tin.getJobId(),
                        tin.getTitle(),
                        tin.getCompanyId(),
                        tenCongTy.get(tin.getCompanyId()),
                        tin.getIndustryId(),
                        tenNganh.get(tin.getIndustryId()),
                        tin.getLocation(),
                        tin.getJobLevel() != null ? tin.getJobLevel().name() : null,
                        tin.getWorkType() != null ? tin.getWorkType().name() : null,
                        tin.getDeadline(),
                        tin.getSubmittedAt()
                ))
                .toList();

        return new AdminTinPendingPageResponse(
                items,
                ketQua.getNumber(),
                ketQua.getSize(),
                ketQua.getTotalElements(),
                ketQua.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public AdminTinDetailResponse getDetail(Long jobId) {
        TinTuyenDung tin = tinTuyenDungRepository.findById(jobId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));

        List<TinKyNang> links = tinKyNangRepository.findByJobId(jobId);
        Map<Long, String> tenDanhMuc = tenDanhMuc(links.stream().map(TinKyNang::getCategoryId).toList());
        List<TinKyNangResponse> skills = links.stream()
                .map(link -> new TinKyNangResponse(
                        link.getCategoryId(),
                        tenDanhMuc.get(link.getCategoryId()),
                        link.getWeight()))
                .toList();

        String industryName = tin.getIndustryId() == null
                ? null
                : tenDanhMuc(List.of(tin.getIndustryId())).get(tin.getIndustryId());

        AdminTinDetailResponse.CompanyInfo company = congTyRepository.findById(tin.getCompanyId())
                .map(this::toCompanyInfo)
                .orElse(null);

        return new AdminTinDetailResponse(
                tin.getJobId(),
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
                industryName,
                company,
                skills,
                tin.getSubmittedAt(),
                tin.getApprovedAt(),
                tin.getCreatedAt(),
                tin.getUpdatedAt()
        );
    }

    /**
     * M26/M27 — duyệt tin đang chờ duyệt (QT-09 bước 2): chuyển {@code PENDING} → {@code APPROVED},
     * đặt {@code approved_at} và hạn nộp. Quản trị viên có thể truyền {@code deadline}; bỏ trống
     * thì giữ hạn còn hiệu lực hoặc mặc định ngày duyệt + 30 (BR-07). Sau khi lưu, phát event để
     * phân tích tin và sinh vector bất đồng bộ (FR-15).
     */
    @Transactional
    public AdminTinDecisionResponse approve(Long jobId, LocalDate deadline) {
        TinTuyenDung tin = requirePendingJob(jobId);
        OffsetDateTime now = OffsetDateTime.now();
        LocalDate homNay = now.toLocalDate();

        if (deadline != null) {
            if (deadline.isBefore(homNay)) {
                throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_DEADLINE",
                        "Hạn nộp không được ở quá khứ.");
            }
            tin.setDeadline(deadline);
        } else if (tin.getDeadline() == null || tin.getDeadline().isBefore(homNay)) {
            tin.setDeadline(homNay.plusDays(SO_NGAY_HAN_NOP_MAC_DINH));
        }

        tin.setStatus(TrangThaiTin.APPROVED);
        tin.setApprovedAt(now);
        tin.setRejectReason(null);
        tin.setUpdatedAt(now);
        TinTuyenDung saved = tinTuyenDungRepository.save(tin);

        applicationEventPublisher.publishEvent(new JobAnalysisRequestedEvent(jobId));
        log.info("Duyệt tin job_id={} deadline={}", jobId, saved.getDeadline());
        return toDecisionResponse(saved,
                new AdminTinDecisionResponse.Analysis(jobId, TRANG_THAI_PHAN_TICH_QUEUED));
    }

    /**
     * M26 — từ chối tin đang chờ duyệt (QT-09 bước 4): bắt buộc có lý do (E2/BR-06),
     * chuyển {@code PENDING} → {@code REJECTED} và lưu lý do để nhà tuyển dụng đọc rồi sửa/gửi lại.
     */
    @Transactional
    public AdminTinDecisionResponse reject(Long jobId, String reason) {
        TinTuyenDung tin = requirePendingJob(jobId);
        if (reason == null || reason.isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_REJECT_REASON_REQUIRED",
                    "Vui lòng nhập lý do từ chối.");
        }

        OffsetDateTime now = OffsetDateTime.now();
        tin.setStatus(TrangThaiTin.REJECTED);
        tin.setRejectReason(reason.trim());
        tin.setUpdatedAt(now);
        TinTuyenDung saved = tinTuyenDungRepository.save(tin);
        log.info("Từ chối tin job_id={}", jobId);
        return toDecisionResponse(saved, null);
    }

    /** Chỉ tin đang {@code PENDING} mới duyệt/từ chối được (QT-09 E3). */
    private TinTuyenDung requirePendingJob(Long jobId) {
        TinTuyenDung tin = tinTuyenDungRepository.findById(jobId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));
        if (tin.getStatus() != TrangThaiTin.PENDING) {
            throw new AuthException(HttpStatus.CONFLICT, "TIN_NOT_PENDING",
                    "Tin không ở trạng thái chờ duyệt.");
        }
        return tin;
    }

    private AdminTinDecisionResponse toDecisionResponse(TinTuyenDung tin,
                                                        AdminTinDecisionResponse.Analysis analysis) {
        return new AdminTinDecisionResponse(
                tin.getJobId(),
                tin.getStatus() != null ? tin.getStatus().name() : null,
                tin.getDeadline(),
                tin.getApprovedAt(),
                tin.getRejectReason(),
                tin.getUpdatedAt(),
                analysis
        );
    }

    private AdminTinDetailResponse.CompanyInfo toCompanyInfo(CongTy company) {
        return new AdminTinDetailResponse.CompanyInfo(
                company.getCompanyId(),
                company.getName(),
                company.getWebsite(),
                company.getAddress(),
                company.getLogoUrl(),
                company.getCompanySize()
        );
    }

    private Map<Long, String> tenCongTy(List<TinTuyenDung> dsTin) {
        List<Long> companyIds = dsTin.stream()
                .map(TinTuyenDung::getCompanyId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (companyIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> names = new LinkedHashMap<>();
        congTyRepository.findAllById(companyIds)
                .forEach(company -> names.put(company.getCompanyId(), company.getName()));
        return names;
    }

    private Map<Long, String> tenNganh(List<TinTuyenDung> dsTin) {
        List<Long> industryIds = dsTin.stream()
                .map(TinTuyenDung::getIndustryId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return tenDanhMuc(industryIds);
    }

    /** Lấy tên từ {@code danh_muc} cho cả kỹ năng và ngành nghề (cùng một bảng). */
    private Map<Long, String> tenDanhMuc(List<Long> categoryIds) {
        List<Long> ids = categoryIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        String placeholders = ids.stream().map(id -> "?").collect(Collectors.joining(", "));
        Map<Long, String> names = new LinkedHashMap<>();
        jdbcTemplate.query(
                "SELECT category_id, name FROM danh_muc WHERE category_id IN (" + placeholders + ")",
                resultSet -> {
                    names.put(resultSet.getLong(1), resultSet.getString(2));
                },
                ids.toArray()
        );
        return names;
    }
}
