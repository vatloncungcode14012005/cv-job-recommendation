package vn.tuyendung.backend.recommendation.service;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import vn.tuyendung.backend.recommendation.dto.AiJobRecommendationRequest;
import vn.tuyendung.backend.recommendation.dto.AiJobRecommendationResponse;

/**
 * M32/FR-23 — gọi {@code POST {AI_SERVICE_URL}/internal/v1/recommendations/job} theo ngân sách
 * 4 giây (§5.3.8): timeout 1,5s và tối đa 1 retry cách 0,5s.
 */
@Component
public class AiJobRecommendationClient {

    private static final Logger log = LoggerFactory.getLogger(AiJobRecommendationClient.class);

    private final RestClient restClient;
    private final String recommendationPath;
    private final String serviceToken;
    private final int maxRetries;
    private final long retryDelayMs;

    public AiJobRecommendationClient(
            RestClient aiRestClient,
            String recommendationPath,
            String serviceToken) {
        this(aiRestClient, recommendationPath, serviceToken, 1, 0L);
    }

    @Autowired
    public AiJobRecommendationClient(
            @Qualifier("aiRecommendationRestClient") RestClient aiRestClient,
            @Value("${app.ai.job-recommendation-path:/internal/v1/recommendations/job}") String recommendationPath,
            @Value("${app.ai.service-token:}") String serviceToken,
            @Value("${app.ai.recommendation.max-retries:1}") int maxRetries,
            @Value("${app.ai.recommendation.retry-delay-ms:500}") long retryDelayMs) {
        this.restClient = aiRestClient;
        this.recommendationPath = recommendationPath;
        this.serviceToken = serviceToken;
        this.maxRetries = Math.max(maxRetries, 0);
        this.retryDelayMs = Math.max(retryDelayMs, 0L);
    }

    public AiJobRecommendationResponse recommend(AiJobRecommendationRequest request) {
        int attempts = 0;
        while (true) {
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
            } catch (HttpClientErrorException exception) {
                throw new AiRecommendationException("Không gọi được dịch vụ gợi ý ứng viên.", exception);
            } catch (RestClientException exception) {
                if (attempts >= maxRetries) {
                    throw new AiRecommendationException("Không gọi được dịch vụ gợi ý ứng viên.", exception);
                }
                attempts++;
                log.warn("Gọi dịch vụ gợi ý ứng viên lần {} thất bại ({}), thử lại sau {}ms",
                        attempts, exception.getMessage(), retryDelayMs);
                sleepRetryDelay();
            }
        }
    }

    private void sleepRetryDelay() {
        if (retryDelayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(retryDelayMs);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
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
