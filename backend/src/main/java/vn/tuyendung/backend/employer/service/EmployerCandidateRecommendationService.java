package vn.tuyendung.backend.employer.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.recommendation.dto.AiJobRecommendationRequest;
import vn.tuyendung.backend.recommendation.dto.AiJobRecommendationResponse;
import vn.tuyendung.backend.recommendation.dto.AiRecommendationRequest;
import vn.tuyendung.backend.candidate.dto.EducationResponse;
import vn.tuyendung.backend.candidate.dto.ExperienceResponse;
import vn.tuyendung.backend.employer.dto.RecommendedCandidateDetailResponse;
import vn.tuyendung.backend.employer.dto.RecommendedCandidateItemResponse;
import vn.tuyendung.backend.employer.dto.RecommendedCandidateResponse;
import vn.tuyendung.backend.candidate.dto.SkillResponse;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository.ProfileCandidate;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository.ProfileData;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository.ProfileExperience;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository.ProfileSkill;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobSkillData;
import vn.tuyendung.backend.common.repository.SkillCatalogRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.recommendation.service.AiJobRecommendationClient;
import vn.tuyendung.backend.recommendation.service.AiRecommendationException;
import vn.tuyendung.backend.candidate.service.CvStorageService;
import vn.tuyendung.backend.common.service.SkillCatalogMatcher;

/**
 * M32/FR-23, QT-11 — gợi ý ứng viên cho một tin của nhà tuyển dụng. Backend lấy vector tin và
 * Top-30 hồ sơ gần nhất đang bật hiển thị (BR-05), gửi sang Recommendation Engine chấm điểm lai
 * rồi ghép tên/vị trí/location với kỹ năng khớp/thiếu để trả cho màn hình M-N3.
 * Chỉ tin đã duyệt của chính công ty mới xem được; lỗi AI được hạ xuống danh sách rỗng.
 */
@Service
@Slf4j
public class EmployerCandidateRecommendationService {

    static final int TOP_N = 30;
    static final int DEFAULT_LIMIT = 10;
    static final int MAX_LIMIT = 10;

    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final String DOCX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    private final TaiKhoanRepository taiKhoanRepository;
    private final CongTyRepository congTyRepository;
    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final CandidateRecommendationRepository candidateRecommendationRepository;
    private final RecommendationDataRepository recommendationDataRepository;
    private final AiJobRecommendationClient aiJobRecommendationClient;
    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final HoSoUngTuyenRepository hoSoUngTuyenRepository;
    private final KyNangUngVienRepository kyNangUngVienRepository;
    private final KinhNghiemRepository kinhNghiemRepository;
    private final HocVanRepository hocVanRepository;
    private final CvRepository cvRepository;
    private final CvStorageService cvStorageService;
    private final SkillCatalogRepository skillCatalogRepository;
    private final BigDecimal alpha;
    private final BigDecimal beta;
    private final BigDecimal gamma;

    public EmployerCandidateRecommendationService(
            TaiKhoanRepository taiKhoanRepository,
            CongTyRepository congTyRepository,
            TinTuyenDungRepository tinTuyenDungRepository,
            CandidateRecommendationRepository candidateRecommendationRepository,
            RecommendationDataRepository recommendationDataRepository,
            AiJobRecommendationClient aiJobRecommendationClient,
            HoSoUngVienRepository hoSoUngVienRepository,
            HoSoUngTuyenRepository hoSoUngTuyenRepository,
            KyNangUngVienRepository kyNangUngVienRepository,
            KinhNghiemRepository kinhNghiemRepository,
            HocVanRepository hocVanRepository,
            CvRepository cvRepository,
            CvStorageService cvStorageService,
            SkillCatalogRepository skillCatalogRepository,
            @Value("${app.recommendation.alpha:0.40}") BigDecimal alpha,
            @Value("${app.recommendation.beta:0.40}") BigDecimal beta,
            @Value("${app.recommendation.gamma:0.20}") BigDecimal gamma) {
        this.taiKhoanRepository = taiKhoanRepository;
        this.congTyRepository = congTyRepository;
        this.tinTuyenDungRepository = tinTuyenDungRepository;
        this.candidateRecommendationRepository = candidateRecommendationRepository;
        this.recommendationDataRepository = recommendationDataRepository;
        this.aiJobRecommendationClient = aiJobRecommendationClient;
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.hoSoUngTuyenRepository = hoSoUngTuyenRepository;
        this.kyNangUngVienRepository = kyNangUngVienRepository;
        this.kinhNghiemRepository = kinhNghiemRepository;
        this.hocVanRepository = hocVanRepository;
        this.cvRepository = cvRepository;
        this.cvStorageService = cvStorageService;
        this.skillCatalogRepository = skillCatalogRepository;
        this.alpha = alpha;
        this.beta = beta;
        this.gamma = gamma;
    }

    @Transactional(readOnly = true)
    public RecommendedCandidateResponse list(Long accountId, Long jobId, int limit, boolean includeMissingSkills) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "AUTH_VALIDATION_ERROR",
                    "Số lượng gợi ý phải từ 1 đến " + MAX_LIMIT + ".");
        }

        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        TinTuyenDung job = requireOwnApprovedJob(jobId, company.getCompanyId());

        Optional<String> jobVector = candidateRecommendationRepository.findJobVectorLiteral(job.getJobId());
        if (jobVector.isEmpty()) {
            return new RecommendedCandidateResponse(List.of());
        }

        List<ProfileCandidate> candidates = candidateRecommendationRepository
                .findTopProfiles(jobVector.get(), TOP_N);
        if (candidates.isEmpty()) {
            return new RecommendedCandidateResponse(List.of());
        }

        Optional<JobData> jobData = recommendationDataRepository
                .findJobs(List.of(job.getJobId())).stream().findFirst();
        if (jobData.isEmpty()) {
            return new RecommendedCandidateResponse(List.of());
        }

        List<Long> profileIds = candidates.stream().map(ProfileCandidate::profileId).toList();
        Map<Long, ProfileData> profiles = candidateRecommendationRepository.findProfiles(profileIds).stream()
                .collect(Collectors.toMap(ProfileData::profileId, Function.identity(), (left, right) -> left));
        Map<Long, List<ProfileSkill>> skills = candidateRecommendationRepository.findSkills(profileIds).stream()
                .collect(Collectors.groupingBy(ProfileSkill::profileId));
        Map<Long, List<ProfileExperience>> experiences = candidateRecommendationRepository
                .findExperiences(profileIds).stream()
                .collect(Collectors.groupingBy(ProfileExperience::profileId));

        SkillCatalogMatcher matcher = SkillCatalogMatcher.from(skillCatalogRepository.findActiveSkills());

        List<AiJobRecommendationRequest.Profile> aiProfiles = new ArrayList<>();
        for (ProfileCandidate candidate : candidates) {
            ProfileData profile = profiles.get(candidate.profileId());
            if (profile == null) {
                continue;
            }
            List<AiRecommendationRequest.Skill> profileSkills = resolveProfileSkills(
                    skills.getOrDefault(candidate.profileId(), List.of()), matcher);
            List<AiRecommendationRequest.Experience> profileExperiences = experiences
                    .getOrDefault(candidate.profileId(), List.of()).stream()
                    .map(experience -> new AiRecommendationRequest.Experience(
                            experience.startDate(), experience.endDate()))
                    .toList();
            aiProfiles.add(new AiJobRecommendationRequest.Profile(
                    candidate.profileId(), candidate.similarity(), profile.location(),
                    profile.desiredSalaryMin(), profile.workType(), profileSkills, profileExperiences));
        }
        if (aiProfiles.isEmpty()) {
            return new RecommendedCandidateResponse(List.of());
        }

        JobData data = jobData.get();
        List<AiRecommendationRequest.JobSkill> jobSkills = recommendationDataRepository
                .findJobSkills(List.of(job.getJobId())).stream()
                .map(skill -> new AiRecommendationRequest.JobSkill(
                        skill.categoryId(), skill.name(), skill.weight()))
                .toList();
        AiJobRecommendationRequest request = new AiJobRecommendationRequest(
                new AiJobRecommendationRequest.Job(
                        job.getJobId(), data.location(), data.salaryMax(), data.minExperience(),
                        data.jobLevel(), data.workType(), jobSkills),
                aiProfiles,
                alpha,
                beta,
                gamma,
                LocalDate.now());

        AiJobRecommendationResponse response;
        try {
            response = aiJobRecommendationClient.recommend(request);
        } catch (AiRecommendationException exception) {
            log.warn("Không chấm được điểm ứng viên gợi ý cho job_id={}: {}",
                    job.getJobId(), exception.getMessage());
            return new RecommendedCandidateResponse(List.of());
        }

        List<RecommendedCandidateItemResponse> items = new ArrayList<>();
        for (AiJobRecommendationResponse.Item item : response.items()) {
            if (items.size() >= limit) {
                break;
            }
            ProfileData profile = profiles.get(item.profileId());
            if (profile == null) {
                continue;
            }
            items.add(new RecommendedCandidateItemResponse(
                    item.profileId(),
                    profile.fullName(),
                    profile.desiredPosition(),
                    profile.location(),
                    item.score(),
                    nullToEmpty(item.matchedSkills()),
                    includeMissingSkills ? nullToEmpty(item.missingSkills()) : List.of()));
        }
        return new RecommendedCandidateResponse(items);
    }

    /**
     * M33/QT-11 bước 3 — mở chi tiết hồ sơ một ứng viên gợi ý cho tin đã duyệt của nhà tuyển
     * dụng. BR-05: chỉ trả khi ứng viên đang bật hiển thị và hồ sơ đã xác nhận; ứng viên không
     * tồn tại/đang ẩn/chưa xác nhận đều trả 404 `UNG_VIEN_NOT_FOUND` để không lộ sự tồn tại.
     */
    @Transactional(readOnly = true)
    public RecommendedCandidateDetailResponse detail(Long accountId, Long jobId, Long profileId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        TinTuyenDung job = requireOwnApprovedJob(jobId, company.getCompanyId());

        HoSoUngVien profile = requireVisibleConfirmedProfile(profileId);
        return toCandidateDetailResponse(job.getJobId(), profile);
    }

    /**
     * Bảng 5.40b — {@code GET /api/v1/employers/me/candidates/{profileId}}: trả chi tiết hồ sơ
     * ứng viên khi ứng viên đang bật hiển thị + đã xác nhận HOẶC đã ứng tuyển vào tin của công ty
     * (BR-05). Hồ sơ đang ẩn và chưa ứng tuyển trả 403 {@code PROFILE_HIDDEN}.
     */
    @Transactional(readOnly = true)
    public RecommendedCandidateDetailResponse detailByProfile(Long accountId, Long profileId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());

        HoSoUngVien profile = hoSoUngVienRepository.findById(profileId)
                .filter(p -> p.getDeletedAt() == null)
                .orElseThrow(EmployerCandidateRecommendationService::candidateNotFound);

        boolean visibleConfirmed = Boolean.TRUE.equals(profile.getVisibilityFlag())
                && profile.getProfileStatus() == TrangThaiHoSo.CONFIRMED;
        boolean appliedToCompany = hoSoUngTuyenRepository
                .existsForEmployerAndProfile(company.getCompanyId(), profileId);
        if (!visibleConfirmed && !appliedToCompany) {
            throw new AuthException(HttpStatus.FORBIDDEN, "PROFILE_HIDDEN",
                    "Ứng viên không chia sẻ hồ sơ.");
        }
        return toCandidateDetailResponse(null, profile);
    }

    private RecommendedCandidateDetailResponse toCandidateDetailResponse(Long jobId, HoSoUngVien profile) {
        Long profileId = profile.getProfileId();
        Cv cv = cvRepository.findActiveByProfile(profileId).stream().findFirst().orElse(null);

        return new RecommendedCandidateDetailResponse(
                jobId,
                profile.getProfileId(),
                profile.getFullName(),
                profile.getTaiKhoan().getEmail(),
                profile.getPhone(),
                profile.getLocation(),
                profile.getDesiredPosition(),
                profile.getDesiredSalaryMin(),
                profile.getDesiredSalaryMax(),
                profile.getWorkType(),
                cv == null
                        ? null
                        : new RecommendedCandidateDetailResponse.CvInfo(
                                cv.getCvId(),
                                cv.getFileName(),
                                cv.getFileType() == null ? null : cv.getFileType().name(),
                                cv.getFileSizeKb(),
                                cv.getUploadedAt(),
                                cv.getExtractionStatus() == null ? null : cv.getExtractionStatus().name(),
                                cv.getFilePath() != null
                                        && !cv.getFilePath().isBlank()
                                        && cv.getFilePurgedAt() == null),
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
     * M33 — tải CV chính (hoặc CV mới nhất còn lại) của ứng viên gợi ý (BR-05). Không có CV hoặc
     * tệp đã bị dọn khỏi đĩa trả 404 `CV_NOT_FOUND`.
     */
    @Transactional(readOnly = true)
    public CvFile cvFile(Long accountId, Long jobId, Long profileId) {
        TaiKhoan account = requireEmployer(accountId);
        CongTy company = requireCompany(account.getAccountId());
        requireOwnApprovedJob(jobId, company.getCompanyId());
        requireVisibleConfirmedProfile(profileId);

        Cv cv = cvRepository.findActiveByProfile(profileId).stream().findFirst()
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND",
                        "Ứng viên chưa có tệp CV."));
        if (cv.getFilePath() == null || cv.getFilePath().isBlank()) {
            throw new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND",
                    "Ứng viên chưa có tệp CV.");
        }
        byte[] data;
        try {
            data = cvStorageService.doc(cv.getFilePath());
        } catch (RuntimeException exception) {
            log.warn("Không đọc được tệp CV cv_id={} của profile_id={}: {}",
                    cv.getCvId(), profileId, exception.toString());
            throw new AuthException(HttpStatus.NOT_FOUND, "CV_NOT_FOUND",
                    "Không tìm thấy tệp CV của ứng viên.");
        }
        boolean pdf = cv.getFileType() == LoaiTepCv.PDF;
        String fileName = cv.getFileName() == null || cv.getFileName().isBlank()
                ? "cv-" + cv.getCvId() + (pdf ? ".pdf" : ".docx")
                : cv.getFileName();
        return new CvFile(data, fileName, pdf ? PDF_CONTENT_TYPE : DOCX_CONTENT_TYPE);
    }

    /**
     * BR-05 — ứng viên phải đang bật hiển thị và hồ sơ đã xác nhận (cùng điều kiện với danh
     * sách gợi ý M32). Sai điều kiện đều trả 404 để không lộ sự tồn tại.
     */
    private HoSoUngVien requireVisibleConfirmedProfile(Long profileId) {
        HoSoUngVien profile = hoSoUngVienRepository.findById(profileId)
                .orElseThrow(EmployerCandidateRecommendationService::candidateNotFound);
        if (profile.getDeletedAt() != null
                || !Boolean.TRUE.equals(profile.getVisibilityFlag())
                || profile.getProfileStatus() != TrangThaiHoSo.CONFIRMED) {
            throw candidateNotFound();
        }
        return profile;
    }

    private static AuthException candidateNotFound() {
        return new AuthException(HttpStatus.NOT_FOUND, "UNG_VIEN_NOT_FOUND",
                "Không tìm thấy hồ sơ ứng viên.");
    }

    private TaiKhoan requireEmployer(Long accountId) {
        TaiKhoan account = taiKhoanRepository.findById(accountId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "AUTH_ACCOUNT_NOT_FOUND",
                        "Không tìm thấy tài khoản."));
        if (account.getRole() != VaiTroTaiKhoan.EMPLOYER) {
            throw new AccessDeniedException("Chỉ tài khoản nhà tuyển dụng được xem ứng viên gợi ý.");
        }
        return account;
    }

    private CongTy requireCompany(Long accountId) {
        return congTyRepository.findByAccountId(accountId)
                .orElseThrow(() -> new AuthException(HttpStatus.CONFLICT, "TIN_COMPANY_REQUIRED",
                        "Vui lòng hoàn thiện hồ sơ công ty trước khi xem ứng viên gợi ý."));
    }

    /**
     * Tin phải thuộc công ty của tài khoản (404 khi của người khác để không lộ sự tồn tại) và
     * đã duyệt — điều kiện trước của QT-11; tin chưa duyệt trả 409.
     */
    private TinTuyenDung requireOwnApprovedJob(Long jobId, Long companyId) {
        TinTuyenDung job = tinTuyenDungRepository.findByJobIdAndCompanyId(jobId, companyId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "TIN_NOT_FOUND",
                        "Không tìm thấy tin tuyển dụng."));
        if (job.getStatus() != TrangThaiTin.APPROVED) {
            throw new AuthException(HttpStatus.CONFLICT, "TIN_NOT_APPROVED",
                    "Chỉ xem được ứng viên gợi ý cho tin đã duyệt.");
        }
        return job;
    }

    private static List<AiRecommendationRequest.Skill> resolveProfileSkills(
            List<ProfileSkill> rawSkills, SkillCatalogMatcher matcher) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return List.of();
        }
        Map<String, AiRecommendationRequest.Skill> resolved = new LinkedHashMap<>();
        for (ProfileSkill skill : rawSkills) {
            Long categoryId = skill.categoryId();
            if (categoryId == null) {
                categoryId = matcher.resolveCategoryId(skill.name());
            }
            String name = matcher.canonicalName(categoryId, skill.name());
            String key = categoryId != null
                    ? "id:" + categoryId
                    : "name:" + SkillCatalogMatcher.normalize(name).replace(" ", "");
            resolved.putIfAbsent(key, new AiRecommendationRequest.Skill(categoryId, name));
        }
        return new ArrayList<>(resolved.values());
    }

    private static List<String> nullToEmpty(List<String> values) {
        return values == null ? List.of() : values;
    }

    /** M33 — tệp CV trả về cho nhà tuyển dụng tải xuống. */
    public record CvFile(byte[] data, String fileName, String contentType) {
    }
}
