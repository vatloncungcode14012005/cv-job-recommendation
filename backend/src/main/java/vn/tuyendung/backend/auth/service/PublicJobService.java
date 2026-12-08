package vn.tuyendung.backend.auth.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.tuyendung.backend.auth.dto.PublicJobDetailResponse;
import vn.tuyendung.backend.auth.dto.PublicJobListItemResponse;
import vn.tuyendung.backend.auth.dto.PublicJobPageResponse;
import vn.tuyendung.backend.auth.dto.TinKyNangResponse;
import vn.tuyendung.backend.auth.entity.HinhThucLamViec;
import vn.tuyendung.backend.auth.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.auth.repository.PublicJobRepository;
import vn.tuyendung.backend.auth.repository.PublicJobRepository.PublicJobDetailRow;
import vn.tuyendung.backend.auth.repository.PublicJobRepository.PublicJobRow;
import vn.tuyendung.backend.auth.repository.PublicJobRepository.SearchFilter;
import vn.tuyendung.backend.auth.repository.RecommendationCacheRepository;
import vn.tuyendung.backend.auth.repository.RecommendationCacheRepository.CachedRecommendation;
import vn.tuyendung.backend.auth.repository.RecommendationDataRepository;
import vn.tuyendung.backend.auth.repository.RecommendationDataRepository.JobSkillData;

/**
 * M12/M13 (QT-05/FR-16) — tìm kiếm, lọc tin tuyển dụng công khai và xem chi tiết tin.
 * Không bắt buộc đăng nhập: khách xem được danh sách và chi tiết tin đã duyệt còn hạn;
 * ứng viên đã đăng nhập và xác nhận hồ sơ còn nhận thêm điểm phù hợp lấy từ cache gợi ý (M17).
 */
@Service
public class PublicJobService {

    static final int SIZE_MAC_DINH = 20;
    static final int SIZE_TOI_DA = 100;
    static final int SIMILAR_JOB_LIMIT = 5;

    private final PublicJobRepository publicJobRepository;
    private final RecommendationDataRepository recommendationDataRepository;
    private final RecommendationCacheRepository recommendationCacheRepository;
    private final HoSoUngVienRepository hoSoUngVienRepository;

    public PublicJobService(
            PublicJobRepository publicJobRepository,
            RecommendationDataRepository recommendationDataRepository,
            RecommendationCacheRepository recommendationCacheRepository,
            HoSoUngVienRepository hoSoUngVienRepository) {
        this.publicJobRepository = publicJobRepository;
        this.recommendationDataRepository = recommendationDataRepository;
        this.recommendationCacheRepository = recommendationCacheRepository;
        this.hoSoUngVienRepository = hoSoUngVienRepository;
    }

    /**
     * QT-05 bước 1–2: lọc tin đã duyệt còn hạn theo từ khoá, ngành nghề, địa điểm, mức lương
     * và hình thức làm việc, trả danh sách kèm phân trang; tin mới duyệt lên trước.
     */
    @Transactional(readOnly = true)
    public PublicJobPageResponse search(
            String keyword,
            Long industryId,
            String location,
            String salaryMin,
            String workType,
            int page,
            int size) {
        int soTrang = Math.max(page, 0);
        int kichThuoc = size <= 0 ? SIZE_MAC_DINH : Math.min(size, SIZE_TOI_DA);

        SearchFilter filter = new SearchFilter(
                keyword, industryId, location, parseSalaryMin(salaryMin), parseWorkType(workType));

        long total = publicJobRepository.count(filter);
        List<PublicJobRow> rows = publicJobRepository.findPage(
                filter, (long) soTrang * kichThuoc, kichThuoc);

        Map<Long, List<String>> tenKyNang = tenKyNangTheoJob(rows.stream().map(PublicJobRow::jobId).toList());

        List<PublicJobListItemResponse> items = rows.stream()
                .map(row -> toListItem(row, tenKyNang.getOrDefault(row.jobId(), List.of())))
                .toList();

        int totalPages = kichThuoc == 0 ? 0 : (int) ((total + kichThuoc - 1) / kichThuoc);
        return new PublicJobPageResponse(items, soTrang, kichThuoc, total, totalPages);
    }

    /**
     * QT-05 bước 3: chi tiết tin công khai. Tin chưa duyệt, đã đóng hoặc quá hạn được coi như
     * không tồn tại với người xem công khai (404 {@code TIN_NOT_FOUND}).
     *
     * @param accountId tài khoản đang đăng nhập, {@code null} nếu là khách
     */
    @Transactional(readOnly = true)
    public PublicJobDetailResponse get(Long jobId, Long accountId) {
        PublicJobDetailRow row = publicJobRepository.findPublicJob(jobId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));

        List<TinKyNangResponse> skills = recommendationDataRepository.findJobSkills(List.of(jobId)).stream()
                .map(skill -> new TinKyNangResponse(skill.categoryId(), skill.name(), skill.weight()))
                .toList();

        return new PublicJobDetailResponse(
                row.jobId(),
                row.title(),
                row.description(),
                row.requiredSkills(),
                row.minExperience(),
                row.jobLevel(),
                row.location(),
                row.salaryMin(),
                row.salaryMax(),
                row.workType(),
                row.deadline(),
                row.industryId(),
                row.industryName(),
                new PublicJobDetailResponse.CompanyInfo(
                        row.companyId(),
                        row.companyName(),
                        row.website(),
                        row.address(),
                        row.companyDescription(),
                        row.companyLogoUrl(),
                        row.companySize()),
                skills,
                row.approvedAt(),
                row.createdAt(),
                matchInfo(accountId, jobId).orElse(null),
                similarJobs(row.jobId(), row.industryId()));
    }

    /** M13 — tối đa 5 tin cùng ngành nghề còn hạn, khác tin đang xem. */
    private List<PublicJobListItemResponse> similarJobs(Long jobId, Long industryId) {
        List<PublicJobRow> rows = publicJobRepository.findSimilarJobs(jobId, industryId, SIMILAR_JOB_LIMIT);
        Map<Long, List<String>> tenKyNang = tenKyNangTheoJob(rows.stream().map(PublicJobRow::jobId).toList());
        return rows.stream()
                .map(row -> toListItem(row, tenKyNang.getOrDefault(row.jobId(), List.of())))
                .toList();
    }

    private static PublicJobListItemResponse toListItem(PublicJobRow row, List<String> skills) {
        return new PublicJobListItemResponse(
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
                skills,
                row.approvedAt());
    }

    /**
     * Điểm phù hợp gần nhất của ứng viên với tin (QT-05 bước 3). Chỉ dùng kết quả đã chấm và
     * lưu trong {@code ket_qua_goi_y} (M15/M17) nên không gọi lại ai-service khi mở tin;
     * hồ sơ chưa xác nhận hoặc tin chưa từng được chấm thì không trả điểm.
     */
    private Optional<PublicJobDetailResponse.MatchInfo> matchInfo(Long accountId, Long jobId) {
        if (accountId == null) {
            return Optional.empty();
        }
        Optional<HoSoUngVien> profile = hoSoUngVienRepository.findByTaiKhoanAccountId(accountId);
        if (profile.isEmpty() || profile.get().getProfileStatus() != TrangThaiHoSo.CONFIRMED) {
            return Optional.empty();
        }
        return recommendationCacheRepository.findLatestFor(profile.get().getProfileId(), jobId)
                .map(cached -> toMatchInfo(cached));
    }

    private static PublicJobDetailResponse.MatchInfo toMatchInfo(CachedRecommendation cached) {
        return new PublicJobDetailResponse.MatchInfo(
                cached.score(),
                cached.matchedSkills() == null ? List.of() : cached.matchedSkills(),
                cached.missingSkills() == null ? List.of() : cached.missingSkills());
    }

    /** Tên kỹ năng của các tin trong trang, nặng nhất trước, để hiển thị thẻ kỹ năng. */
    private Map<Long, List<String>> tenKyNangTheoJob(List<Long> jobIds) {
        if (jobIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<JobSkillData>> theoJob = recommendationDataRepository.findJobSkills(jobIds).stream()
                .collect(Collectors.groupingBy(JobSkillData::jobId));

        Map<Long, List<String>> ketQua = new LinkedHashMap<>();
        theoJob.forEach((jobId, skills) -> ketQua.put(jobId, skills.stream()
                .sorted(Comparator
                        .comparing((JobSkillData skill) -> skill.weight() == null ? 0 : skill.weight())
                        .reversed()
                        .thenComparing(skill -> skill.name() == null ? "" : skill.name()))
                .map(JobSkillData::name)
                .toList()));
        return ketQua;
    }

    private BigDecimal parseSalaryMin(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            BigDecimal salary = new BigDecimal(value.strip());
            if (salary.signum() < 0) {
                throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_SALARY",
                        "Mức lương lọc không được âm.");
            }
            return salary;
        } catch (NumberFormatException exception) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_SALARY",
                    "Mức lương lọc không hợp lệ: " + value);
        }
    }

    private HinhThucLamViec parseWorkType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.strip().toUpperCase(Locale.ROOT).replace('-', '_');
        return switch (normalized) {
            case "FULLTIME", "FULL_TIME" -> HinhThucLamViec.FULLTIME;
            case "PARTTIME", "PART_TIME" -> HinhThucLamViec.PARTTIME;
            case "REMOTE" -> HinhThucLamViec.REMOTE;
            case "INTERNSHIP" -> HinhThucLamViec.INTERNSHIP;
            default -> throw new AuthException(HttpStatus.BAD_REQUEST, "TIN_INVALID_WORK_TYPE",
                    "Hình thức làm việc không hợp lệ: " + value);
        };
    }
}
