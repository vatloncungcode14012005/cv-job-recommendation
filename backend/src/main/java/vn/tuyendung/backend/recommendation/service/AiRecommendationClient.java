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

import vn.tuyendung.backend.recommendation.dto.AiRecommendationRequest;
import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;

/**
 * Gọi {@code POST {AI_SERVICE_URL}/internal/v1/recommendations/candidate} (M15/FR-21, FR-22).
 * Tuân thủ ngân sách 4 giây (§5.3.8): timeout 1,5s và tối đa 1 retry cách 0,5s.
 */
@Component
public class AiRecommendationClient {

    private static final Logger log = LoggerFactory.getLogger(AiRecommendationClient.class);

    private final RestClient restClient;
    private final String recommendationPath;
    private final String serviceToken;
    private final int maxRetries;
    private final long retryDelayMs;

    public AiRecommendationClient(
            RestClient aiRestClient,
            String recommendationPath,
            String serviceToken) {
        this(aiRestClient, recommendationPath, serviceToken, 1, 0L);
    }

    @Autowired
    public AiRecommendationClient(
            @Qualifier("aiRecommendationRestClient") RestClient aiRestClient,
            @Value("${app.ai.recommendation-path:/internal/v1/recommendations/candidate}") String recommendationPath,
            @Value("${app.ai.service-token:}") String serviceToken,
            @Value("${app.ai.recommendation.max-retries:1}") int maxRetries,
            @Value("${app.ai.recommendation.retry-delay-ms:500}") long retryDelayMs) {
        this.restClient = aiRestClient;
        this.recommendationPath = recommendationPath;
        this.serviceToken = serviceToken;
        this.maxRetries = Math.max(maxRetries, 0);
        this.retryDelayMs = Math.max(retryDelayMs, 0L);
    }

    public AiRecommendationResponse recommend(AiRecommendationRequest request) {
        int attempts = 0;
        while (true) {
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
            } catch (HttpClientErrorException exception) {
                throw new AiRecommendationException("Không gọi được dịch vụ gợi ý việc làm.", exception);
            } catch (RestClientException exception) {
                if (attempts >= maxRetries) {
                    throw new AiRecommendationException("Không gọi được dịch vụ gợi ý việc làm.", exception);
                }
                attempts++;
                log.warn("Gọi dịch vụ gợi ý việc làm lần {} thất bại ({}), thử lại sau {}ms",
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
