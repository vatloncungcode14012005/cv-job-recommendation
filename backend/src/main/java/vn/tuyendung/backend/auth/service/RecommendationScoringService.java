package vn.tuyendung.backend.auth.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import vn.tuyendung.backend.auth.dto.AiRecommendationRequest;
import vn.tuyendung.backend.auth.dto.AiRecommendationResponse;
import vn.tuyendung.backend.auth.dto.JobCandidate;
import vn.tuyendung.backend.auth.dto.SkillCatalogEntry;
import vn.tuyendung.backend.auth.repository.RecommendationDataRepository;
import vn.tuyendung.backend.auth.repository.RecommendationDataRepository.CandidateSkillData;
import vn.tuyendung.backend.auth.repository.RecommendationDataRepository.JobData;
import vn.tuyendung.backend.auth.repository.RecommendationDataRepository.JobSkillData;
import vn.tuyendung.backend.auth.repository.RecommendationDataRepository.ProfileData;
import vn.tuyendung.backend.auth.repository.SkillCatalogRepository;

/**
 * M15/FR-21, FR-22 — ghép dữ liệu hồ sơ với Top-30 tin (M14) rồi gọi Recommendation Engine
 * chấm điểm lai. Kỹ năng ứng viên được chuẩn hoá về {@code category_id} qua tên/aliases
 * trong {@code danh_muc} trước khi gửi sang ai-service.
 */
@Service
public class RecommendationScoringService {

    private final JobRecommendationService jobRecommendationService;
    private final RecommendationDataRepository recommendationDataRepository;
    private final SkillCatalogRepository skillCatalogRepository;
    private final AiRecommendationClient aiRecommendationClient;
    private final BigDecimal alpha;
    private final BigDecimal beta;
    private final BigDecimal gamma;

    public RecommendationScoringService(
            JobRecommendationService jobRecommendationService,
            RecommendationDataRepository recommendationDataRepository,
            SkillCatalogRepository skillCatalogRepository,
            AiRecommendationClient aiRecommendationClient,
            @Value("${app.recommendation.alpha:0.40}") BigDecimal alpha,
            @Value("${app.recommendation.beta:0.40}") BigDecimal beta,
            @Value("${app.recommendation.gamma:0.20}") BigDecimal gamma) {
        this.jobRecommendationService = jobRecommendationService;
        this.recommendationDataRepository = recommendationDataRepository;
        this.skillCatalogRepository = skillCatalogRepository;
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
        List<SkillCatalogEntry> catalog = skillCatalogRepository.findActiveSkills();
        Map<String, Long> aliasToId = new HashMap<>();
        Map<Long, String> idToName = new HashMap<>();
        for (SkillCatalogEntry entry : catalog) {
            if (entry.categoryId() == null) {
                continue;
            }
            idToName.put(entry.categoryId(), entry.name());
            addAlias(aliasToId, entry.name(), entry.categoryId());
            for (String alias : entry.aliases()) {
                addAlias(aliasToId, alias, entry.categoryId());
            }
        }

        Map<String, AiRecommendationRequest.Skill> resolved = new LinkedHashMap<>();
        for (CandidateSkillData skill : skills) {
            Long categoryId = skill.categoryId();
            if (categoryId == null) {
                categoryId = aliasToId.get(normalize(skill.name()));
            }
            String name = categoryId == null
                    ? skill.name()
                    : idToName.getOrDefault(categoryId, skill.name());
            String key = categoryId == null ? "name:" + normalize(name).replace(" ", "") : "id:" + categoryId;
            resolved.putIfAbsent(key, new AiRecommendationRequest.Skill(categoryId, name));
        }
        return new ArrayList<>(resolved.values());
    }

    private static void addAlias(Map<String, Long> aliasToId, String needle, Long categoryId) {
        String key = normalize(needle);
        if (!key.isBlank()) {
            aliasToId.putIfAbsent(key, categoryId);
        }
    }

    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(value, Normalizer.Form.NFD);
        String withoutMarks = decomposed.replaceAll("\\p{M}+", "");
        return withoutMarks
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }
}
