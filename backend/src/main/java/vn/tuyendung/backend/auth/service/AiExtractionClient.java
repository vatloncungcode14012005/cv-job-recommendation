package vn.tuyendung.backend.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.http.HttpEntity;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import vn.tuyendung.backend.auth.dto.AiExtractionResponse;

/**
 * Gọi {@code POST {AI_SERVICE_URL}/internal/v1/cv-analysis/extract} (M10).
 * Hợp đồng tối thiểu: multipart field {@code file}, trả {@code {"text": "...", "page_count": n}}.
 */
@Component
public class AiExtractionClient {

    private final RestClient restClient;
    private final String extractPath;
    private final String serviceToken;

    public AiExtractionClient(RestClient aiRestClient,
                              @Value("${app.ai.extract-path:/internal/v1/cv-analysis/extract}") String extractPath,
                              @Value("${app.ai.service-token:}") String serviceToken) {
        this.restClient = aiRestClient;
        this.extractPath = extractPath;
        this.serviceToken = serviceToken;
    }

    public String extractText(String fileName, MediaType contentType, byte[] data) {
        ByteArrayResource fileResource = new ByteArrayResource(data) {
            @Override
            public String getFilename() {
                return fileName;
            }
        };

        MultipartBodyBuilder bodyBuilder = new MultipartBodyBuilder();
        bodyBuilder.part("file", fileResource).contentType(contentType);
        MultiValueMap<String, HttpEntity<?>> parts = bodyBuilder.build();

        try {
            AiExtractionResponse response = restClient.post()
                    .uri(extractPath)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .headers(headers -> {
                        if (serviceToken != null && !serviceToken.isBlank()) {
                            headers.set("X-Service-Token", serviceToken);
                        }
                    })
                    .body(parts)
                    .retrieve()
                    .body(AiExtractionResponse.class);

            if (response == null || response.text() == null || response.text().isBlank()) {
                throw new AiExtractionException("Dịch vụ AI trả về văn bản rỗng.");
            }
            return response.text();
        } catch (RestClientException exception) {
            throw new AiExtractionException("Không gọi được dịch vụ trích xuất CV.", exception);
        }
    }
}
