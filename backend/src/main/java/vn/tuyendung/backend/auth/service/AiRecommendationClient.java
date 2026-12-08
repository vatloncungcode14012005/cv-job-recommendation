package vn.tuyendung.backend.auth.service;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import vn.tuyendung.backend.auth.dto.AiRecommendationRequest;
import vn.tuyendung.backend.auth.dto.AiRecommendationResponse;

/**
 * Gọi {@code POST {AI_SERVICE_URL}/internal/v1/recommendations/candidate} (M15/FR-21, FR-22).
 */
@Component
public class AiRecommendationClient {

    private final RestClient restClient;
    private final String recommendationPath;
    private final String serviceToken;

    public AiRecommendationClient(
            RestClient aiRestClient,
            @Value("${app.ai.recommendation-path:/internal/v1/recommendations/candidate}") String recommendationPath,
            @Value("${app.ai.service-token:}") String serviceToken) {
        this.restClient = aiRestClient;
        this.recommendationPath = recommendationPath;
        this.serviceToken = serviceToken;
    }

    public AiRecommendationResponse recommend(AiRecommendationRequest request) {
        try {
            AiRecommendationResponse response = restClient.post()
                    .uri(recommendationPath)
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> {
                        if (serviceToken != null && !serviceToken.isBlank()) {
                            headers.set("X-Service-Token", serviceToken);
                        }
                    })
                    .body(request)
                    .retrieve()
                    .body(AiRecommendationResponse.class);

            kiemTra(response);
            return response;
        } catch (RestClientException exception) {
            throw new AiRecommendationException("Không gọi được dịch vụ gợi ý việc làm.", exception);
        }
    }

    private void kiemTra(AiRecommendationResponse response) {
        if (response == null || response.items() == null) {
            throw new AiRecommendationException("Dịch vụ AI trả danh sách gợi ý không hợp lệ.");
        }
        for (AiRecommendationResponse.Item item : response.items()) {
            if (item == null || item.jobId() == null || item.score() == null) {
                throw new AiRecommendationException("Dịch vụ AI trả một gợi ý thiếu mã tin hoặc điểm.");
            }
            BigDecimal score = item.score();
            if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new AiRecommendationException("Dịch vụ AI trả điểm gợi ý ngoài khoảng 0–100.");
            }
        }
    }
}
