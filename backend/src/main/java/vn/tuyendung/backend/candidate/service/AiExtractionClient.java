package vn.tuyendung.backend.candidate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import vn.tuyendung.backend.candidate.dto.AiExtractionResponse;
import vn.tuyendung.backend.common.dto.SkillCatalogEntry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gọi {@code POST {AI_SERVICE_URL}/internal/v1/cv-analysis/extract} (FR-07, M10, M42).
 * Gửi kèm danh mục kỹ năng ({@code skill_catalog}) và nhận dữ liệu trích xuất có cấu trúc.
 */
@Component
public class AiExtractionClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String extractPath;
    private final String serviceToken;

    public AiExtractionClient(RestClient aiRestClient,
                              ObjectMapper objectMapper,
                              @Value("${app.ai.extract-path:/internal/v1/cv-analysis/extract}") String extractPath,
                              @Value("${app.ai.service-token:}") String serviceToken) {
        this.restClient = aiRestClient;
        this.objectMapper = objectMapper;
        this.extractPath = extractPath;
        this.serviceToken = serviceToken;
    }

    public String extractText(String fileName, MediaType contentType, byte[] data) {
        return extract(fileName, contentType, data, List.of()).text();
    }

    public AiExtractionResponse extract(String fileName,
                                        MediaType contentType,
                                        byte[] data,
                                        List<SkillCatalogEntry> skillCatalog) {
        ByteArrayResource fileResource = new ByteArrayResource(data) {
            @Override
            public String getFilename() {
                return fileName;
            }
        };

        MultipartBodyBuilder bodyBuilder = new MultipartBodyBuilder();
        bodyBuilder.part("file", fileResource).contentType(contentType);
        if (skillCatalog != null && !skillCatalog.isEmpty()) {
            bodyBuilder.part("skill_catalog", serializeCatalog(skillCatalog))
                    .contentType(MediaType.TEXT_PLAIN);
        }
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
                throw new AiExtractionException("CV_EXTRACT_EMPTY", "Dịch vụ AI trả về văn bản rỗng.", null);
            }
            return response;
        } catch (HttpStatusCodeException exception) {
            throw parseErrorResponse(exception);
        } catch (RestClientException exception) {
            throw new AiExtractionException("CV_EXTRACT_FAILED", "Không gọi được dịch vụ trích xuất CV.", exception);
        }
    }

    private String serializeCatalog(List<SkillCatalogEntry> skillCatalog) {
        try {
            List<Map<String, Object>> payload = skillCatalog.stream()
                    .map(entry -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("category_id", entry.categoryId());
                        item.put("name", entry.name());
                        item.put("aliases", entry.aliases() == null ? List.of() : entry.aliases());
                        return item;
                    })
                    .toList();
            return objectMapper.writeValueAsString(payload);
        } catch (Exception exception) {
            throw new IllegalStateException("Không tuần tự hóa được danh mục kỹ năng.", exception);
        }
    }

    private AiExtractionException parseErrorResponse(HttpStatusCodeException exception) {
        String body = exception.getResponseBodyAsString();
        if (body != null && !body.isBlank()) {
            try {
                JsonNode detail = objectMapper.readTree(body).path("detail");
                String code = detail.path("code").asText(null);
                String message = detail.path("message").asText(null);
                if (code != null && !code.isBlank()) {
                    String msg = (message != null && !message.isBlank())
                            ? message
                            : "Không gọi được dịch vụ trích xuất CV.";
                    return new AiExtractionException(code, msg, exception);
                }
            } catch (Exception ignored) {
                // Bỏ qua nếu body không phải JSON chuẩn của FastAPI.
            }
        }
        return new AiExtractionException("CV_EXTRACT_FAILED", "Không gọi được dịch vụ trích xuất CV.", exception);
    }
}
