package vn.tuyendung.backend.auth.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import vn.tuyendung.backend.auth.dto.AiJobAnalysisRequest;
import vn.tuyendung.backend.auth.dto.AiJobAnalysisResponse;

/**
 * Gọi {@code POST {AI_SERVICE_URL}/internal/v1/job-analysis/extract} (M27/FR-15).
 */
@Component
public class AiJobAnalysisClient {

    public static final int DIMENSION = 384;

    private final RestClient restClient;
    private final String jobAnalysisPath;
    private final String serviceToken;

    public AiJobAnalysisClient(RestClient aiRestClient,
                               @Value("${app.ai.job-analysis-path:/internal/v1/job-analysis/extract}") String jobAnalysisPath,
                               @Value("${app.ai.service-token:}") String serviceToken) {
        this.restClient = aiRestClient;
        this.jobAnalysisPath = jobAnalysisPath;
        this.serviceToken = serviceToken;
    }

    public AiJobAnalysisResponse analyze(AiJobAnalysisRequest request) {
        try {
            AiJobAnalysisResponse response = restClient.post()
                    .uri(jobAnalysisPath)
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> {
                        if (serviceToken != null && !serviceToken.isBlank()) {
                            headers.set("X-Service-Token", serviceToken);
                        }
                    })
                    .body(request)
                    .retrieve()
                    .body(AiJobAnalysisResponse.class);

            kiemTraVector(response);
            return response;
        } catch (RestClientException exception) {
            throw new AiJobAnalysisException("Không gọi được dịch vụ phân tích tin.", exception);
        }
    }

    private void kiemTraVector(AiJobAnalysisResponse response) {
        List<Double> vector = response == null ? null : response.vector();
        if (vector == null || vector.size() != DIMENSION) {
            throw new AiJobAnalysisException("Dịch vụ AI trả vector tin không đúng " + DIMENSION + " chiều.");
        }
        for (Double value : vector) {
            if (value == null || !Double.isFinite(value)) {
                throw new AiJobAnalysisException("Dịch vụ AI trả vector tin không hợp lệ.");
            }
        }
        if (response.dimension() != null && response.dimension() != DIMENSION) {
            throw new AiJobAnalysisException("Dịch vụ AI trả dimension tin không khớp.");
        }
    }
}
