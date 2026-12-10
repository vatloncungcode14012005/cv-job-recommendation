package vn.tuyendung.backend.recommendation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import vn.tuyendung.backend.recommendation.dto.AiEmbeddingResponse;

import java.util.List;
import java.util.Map;

/**
 * Gọi {@code POST {AI_SERVICE_URL}/internal/v1/embeddings/profile} (hợp đồng M44).
 * Endpoint phía ai-service thuộc M44; khi chưa có, lỗi được xử lý như "chưa sinh được vector".
 */
@Component
public class AiEmbeddingClient {

    public static final int DIMENSION = 384;

    private final RestClient restClient;
    private final String embeddingPath;
    private final String serviceToken;

    public AiEmbeddingClient(RestClient aiRestClient,
                             @Value("${app.ai.embedding-path:/internal/v1/embeddings/profile}") String embeddingPath,
                             @Value("${app.ai.service-token:}") String serviceToken) {
        this.restClient = aiRestClient;
        this.embeddingPath = embeddingPath;
        this.serviceToken = serviceToken;
    }

    public AiEmbeddingResponse embed(String text) {
        try {
            AiEmbeddingResponse response = restClient.post()
                    .uri(embeddingPath)
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> {
                        if (serviceToken != null && !serviceToken.isBlank()) {
                            headers.set("X-Service-Token", serviceToken);
                        }
                    })
                    .body(Map.of("text", text))
                    .retrieve()
                    .body(AiEmbeddingResponse.class);

            kiemTraVector(response);
            return response;
        } catch (RestClientException exception) {
            throw new AiEmbeddingException("Không gọi được dịch vụ sinh vector hồ sơ.", exception);
        }
    }

    private void kiemTraVector(AiEmbeddingResponse response) {
        List<Double> vector = response == null ? null : response.vector();
        if (vector == null || vector.size() != DIMENSION) {
            throw new AiEmbeddingException("Dịch vụ AI trả vector không đúng " + DIMENSION + " chiều.");
        }
        for (Double value : vector) {
            if (value == null || !Double.isFinite(value)) {
                throw new AiEmbeddingException("Dịch vụ AI trả vector không hợp lệ.");
            }
        }
        if (response.dimension() != null && response.dimension() != DIMENSION) {
            throw new AiEmbeddingException("Dịch vụ AI trả dimension không khớp.");
        }
    }
}
