package vn.tuyendung.backend.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class AiClientConfig {

    /**
     * Client dùng chung cho tác vụ bất đồng bộ trích xuất CV / phân tích tin / sinh vector
     * (timeout đọc dài 30s).
     */
    @Bean
    @Primary
    public RestClient aiRestClient(RestClient.Builder builder,
                                   @Value("${app.ai.base-url:http://localhost:8000}") String baseUrl,
                                   @Value("${app.ai.connect-timeout-ms:2000}") int connectTimeoutMs,
                                   @Value("${app.ai.read-timeout-ms:30000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeoutMs);
        requestFactory.setReadTimeout(readTimeoutMs);

        return builder
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    /**
     * Client riêng cho luồng gợi ý theo ngân sách 4 giây (§5.3.8): timeout 1,5s mỗi lần gọi.
     */
    @Bean("aiRecommendationRestClient")
    public RestClient aiRecommendationRestClient(
            RestClient.Builder builder,
            @Value("${app.ai.base-url:http://localhost:8000}") String baseUrl,
            @Value("${app.ai.recommendation.connect-timeout-ms:1000}") int connectTimeoutMs,
            @Value("${app.ai.recommendation.read-timeout-ms:1500}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeoutMs);
        requestFactory.setReadTimeout(readTimeoutMs);

        return builder
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }
}
