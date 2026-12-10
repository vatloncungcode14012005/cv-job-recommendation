package vn.tuyendung.backend.recommendation.service;

import java.util.List;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.recommendation.dto.JobCandidate;
import vn.tuyendung.backend.recommendation.repository.JobRecommendationRepository;

/**
 * M14/FR-21 — lấy Top-30 tin gần hồ sơ đã xác nhận nhất theo vector, sau khi lọc cứng
 * tin {@code APPROVED}, còn hạn và chưa ứng tuyển. Chấm điểm lai thuộc M15.
 */
@Service
@RequiredArgsConstructor
public class JobRecommendationService {

    static final int TOP_CANDIDATE_LIMIT = 30;

    private final JobRecommendationRepository jobRecommendationRepository;

    public List<JobCandidate> findTopCandidates(Long profileId) {
        if (profileId == null) {
            return List.of();
        }
        return jobRecommendationRepository.findProfileVectorLiteral(profileId)
                .map(vector -> jobRecommendationRepository.findTopJobCandidates(
                        vector, profileId, TOP_CANDIDATE_LIMIT))
                .orElseGet(List::of);
    }
}
