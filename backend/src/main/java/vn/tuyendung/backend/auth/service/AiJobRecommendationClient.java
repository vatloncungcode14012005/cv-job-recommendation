package vn.tuyendung.backend.auth.service;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import vn.tuyendung.backend.auth.dto.AiJobRecommendationRequest;
import vn.tuyendung.backend.auth.dto.AiJobRecommendationResponse;

/**
 * M32/FR-23 — gọi {@code POST {AI_SERVICE_URL}/internal/v1/recommendations/job} để chấm điểm
 * một tin với Top-30 hồ sơ ứng viên backend đã lọc bằng pgvector.
 */
@Component
public class AiJobRecommendationClient {

    private final RestClient restClient;
    private final String recommendationPath;
    private final String serviceToken;

    public AiJobRecommendationClient(
            RestClient aiRestClient,
            @Value("${app.ai.job-recommendation-path:/internal/v1/recommendations/job}") String recommendationPath,
            @Value("${app.ai.service-token:}") String serviceToken) {
        this.restClient = aiRestClient;
        this.recommendationPath = recommendationPath;
        this.serviceToken = serviceToken;
    }

    public AiJobRecommendationResponse recommend(AiJobRecommendationRequest request) {
        try {
            AiJobRecommendationResponse response = restClient.post()
                    .uri(recommendationPath)
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> {
                        if (serviceToken != null && !serviceToken.isBlank()) {
                            headers.set("X-Service-Token", serviceToken);
                        }
                    })
                    .body(request)
                    .retrieve()
                    .body(AiJobRecommendationResponse.class);

            kiemTra(response);
            return response;
        } catch (RestClientException exception) {
            throw new AiRecommendationException("Không gọi được dịch vụ gợi ý ứng viên.", exception);
        }
    }

    private void kiemTra(AiJobRecommendationResponse response) {
        if (response == null || response.items() == null) {
            throw new AiRecommendationException("Dịch vụ AI trả danh sách gợi ý ứng viên không hợp lệ.");
        }
        for (AiJobRecommendationResponse.Item item : response.items()) {
            if (item == null || item.profileId() == null || item.score() == null) {
                throw new AiRecommendationException(
                        "Dịch vụ AI trả một gợi ý thiếu mã hồ sơ hoặc điểm.");
            }
            BigDecimal score = item.score();
            if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new AiRecommendationException("Dịch vụ AI trả điểm gợi ý ngoài khoảng 0–100.");
            }
        }
    }
}
