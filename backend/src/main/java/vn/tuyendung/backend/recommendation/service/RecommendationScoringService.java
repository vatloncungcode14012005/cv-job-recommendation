package vn.tuyendung.backend.recommendation.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import vn.tuyendung.backend.recommendation.dto.AiRecommendationRequest;
import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;
import vn.tuyendung.backend.recommendation.dto.JobCandidate;
import vn.tuyendung.backend.common.dto.SkillCatalogEntry;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.CandidateSkillData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobSkillData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.ProfileData;
import vn.tuyendung.backend.common.repository.SkillCatalogRepository;
import vn.tuyendung.backend.common.service.SkillCatalogMatcher;

/**
 * M15/FR-21, FR-22 — ghép dữ liệu hồ sơ với Top-30 tin (M14) rồi gọi Recommendation Engine
 * chấm điểm lai. Kỹ năng ứng viên được chuẩn hoá về {@code category_id} qua tên/aliases
 * trong {@code danh_muc} trước khi gửi sang ai-service.
 */
@Service
public class RecommendationScoringService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationScoringService.class);

    private final JobRecommendationService jobRecommendationService;
    private final RecommendationDataRepository recommendationDataRepository;
    private final SkillCatalogRepository skillCatalogRepository;
    private final EmbeddingRepository embeddingRepository;
    private final AiRecommendationClient aiRecommendationClient;
    private final BigDecimal alpha;
    private final BigDecimal beta;
    private final BigDecimal gamma;

    public RecommendationScoringService(
            JobRecommendationService jobRecommendationService,
            RecommendationDataRepository recommendationDataRepository,
            SkillCatalogRepository skillCatalogRepository,
            EmbeddingRepository embeddingRepository,
            AiRecommendationClient aiRecommendationClient,
            @Value("${app.recommendation.alpha:0.40}") BigDecimal alpha,
            @Value("${app.recommendation.beta:0.40}") BigDecimal beta,
            @Value("${app.recommendation.gamma:0.20}") BigDecimal gamma) {
        this.jobRecommendationService = jobRecommendationService;
        this.recommendationDataRepository = recommendationDataRepository;
        this.skillCatalogRepository = skillCatalogRepository;
        this.embeddingRepository = embeddingRepository;
        this.aiRecommendationClient = aiRecommendationClient;
        this.alpha = alpha;
        this.beta = beta;
        this.gamma = gamma;
    }

    /**
     * Chấm điểm Top-30 tin gần hồ sơ nhất. Trả danh sách đã sắp giảm dần theo điểm từ ai-service;
     * cắt Top-10, lọc ngưỡng 50% và nhánh dự phòng thuộc M16.
     */
    public List<AiRecommendationResponse.Item> scoreTopCandidates(Long profileId) {
        if (profileId == null) {
            return List.of();
        }
        List<JobCandidate> candidates = jobRecommendationService.findTopCandidates(profileId);
        if (candidates.isEmpty()) {
            return List.of();
        }
        Optional<ProfileData> profile = recommendationDataRepository.findProfile(profileId);
        if (profile.isEmpty()) {
            return List.of();
        }

        List<Long> jobIds = candidates.stream().map(JobCandidate::jobId).toList();
        Map<Long, JobData> jobData = recommendationDataRepository.findJobs(jobIds).stream()
                .collect(Collectors.toMap(JobData::jobId, Function.identity(), (left, right) -> left));
        Map<Long, List<JobSkillData>> jobSkills = recommendationDataRepository.findJobSkills(jobIds).stream()
                .collect(Collectors.groupingBy(JobSkillData::jobId));

        List<AiRecommendationRequest.Job> jobs = new ArrayList<>();
        for (JobCandidate candidate : candidates) {
            JobData data = jobData.get(candidate.jobId());
            if (data == null) {
                continue;
            }
            jobs.add(new AiRecommendationRequest.Job(
                    candidate.jobId(),
                    candidate.similarity(),
                    data.minExperience(),
                    data.jobLevel(),
                    data.location(),
                    data.salaryMax(),
                    data.workType(),
                    toJobSkills(jobSkills.getOrDefault(candidate.jobId(), List.of()))));
        }
        if (jobs.isEmpty()) {
            return List.of();
        }

        List<AiRecommendationRequest.Skill> skills = resolveSkills(
                recommendationDataRepository.findSkills(profileId));
        List<AiRecommendationRequest.Experience> experiences = recommendationDataRepository
                .findExperiences(profileId).stream()
                .map(experience -> new AiRecommendationRequest.Experience(
                        experience.startDate(), experience.endDate()))
                .toList();

        ProfileData data = profile.get();
        AiRecommendationRequest request = new AiRecommendationRequest(
                new AiRecommendationRequest.Profile(
                        profileId, data.location(), data.desiredSalaryMin(), data.workType(), skills, experiences),
                jobs,
                alpha,
                beta,
                gamma,
                LocalDate.now());

        AiRecommendationResponse response = aiRecommendationClient.recommend(request);
        return response.items();
    }

    /**
     * Chấm điểm một cặp hồ sơ – tin cụ thể (dùng khi ứng tuyển mà tin chưa có trong cache gợi ý).
     * Lỗi AI không làm hỏng luồng ứng tuyển: trả {@link Optional#empty()}.
     */
    public Optional<AiRecommendationResponse.Item> scoreSingleJob(Long profileId, Long jobId) {
        if (profileId == null || jobId == null) {
            return Optional.empty();
        }
        Optional<ProfileData> profile = recommendationDataRepository.findProfile(profileId);
        Optional<JobData> jobData = recommendationDataRepository.findJobs(List.of(jobId)).stream().findFirst();
        if (profile.isEmpty() || jobData.isEmpty()) {
            return Optional.empty();
        }
        JobData data = jobData.get();
        double simSemantic = embeddingRepository.findCosineSimilarity(profileId, jobId).orElse(0.0);
        List<AiRecommendationRequest.JobSkill> jobSkills = toJobSkills(
                recommendationDataRepository.findJobSkills(List.of(jobId)));
        List<AiRecommendationRequest.Skill> skills = resolveSkills(
                recommendationDataRepository.findSkills(profileId));
        List<AiRecommendationRequest.Experience> experiences = recommendationDataRepository
                .findExperiences(profileId).stream()
                .map(experience -> new AiRecommendationRequest.Experience(
                        experience.startDate(), experience.endDate()))
                .toList();

        ProfileData profileData = profile.get();
        AiRecommendationRequest request = new AiRecommendationRequest(
                new AiRecommendationRequest.Profile(
                        profileId, profileData.location(), profileData.desiredSalaryMin(),
                        profileData.workType(), skills, experiences),
                List.of(new AiRecommendationRequest.Job(
                        jobId, simSemantic, data.minExperience(), data.jobLevel(),
                        data.location(), data.salaryMax(), data.workType(), jobSkills)),
                alpha,
                beta,
                gamma,
                LocalDate.now());
        try {
            AiRecommendationResponse response = aiRecommendationClient.recommend(request);
            return response.items().stream().findFirst();
        } catch (AiRecommendationException exception) {
            log.warn("Không chấm được snapshot cho profile_id={}, job_id={}: {}",
                    profileId, jobId, exception.getMessage());
            return Optional.empty();
        }
    }

    private List<AiRecommendationRequest.JobSkill> toJobSkills(List<JobSkillData> skills) {
        return skills.stream()
                .map(skill -> new AiRecommendationRequest.JobSkill(
                        skill.categoryId(), skill.name(), skill.weight()))
                .toList();
    }

    /**
     * Chuẩn hoá kỹ năng ứng viên: ưu tiên {@code category_id} đã lưu, nếu thiếu thì tra theo
     * tên chuẩn/aliases (bỏ dấu tiếng Việt). Kỹ năng ngoài danh mục được giữ nguyên tên.
     */
    List<AiRecommendationRequest.Skill> resolveSkills(List<CandidateSkillData> skills) {
        if (skills == null || skills.isEmpty()) {
            return List.of();
        }
        SkillCatalogMatcher matcher = SkillCatalogMatcher.from(skillCatalogRepository.findActiveSkills());

        Map<String, AiRecommendationRequest.Skill> resolved = new LinkedHashMap<>();
        for (CandidateSkillData skill : skills) {
            Long categoryId = skill.categoryId();
            if (categoryId == null) {
                categoryId = matcher.resolveCategoryId(skill.name());
            }
            String name = matcher.canonicalName(categoryId, skill.name());
            String key = categoryId == null ? "name:" + normalize(name).replace(" ", "") : "id:" + categoryId;
            resolved.putIfAbsent(key, new AiRecommendationRequest.Skill(categoryId, name));
        }
        return new ArrayList<>(resolved.values());
    }

    static String normalize(String value) {
        return SkillCatalogMatcher.normalize(value);
    }
}
