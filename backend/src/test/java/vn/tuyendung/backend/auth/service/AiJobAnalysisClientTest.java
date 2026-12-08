package vn.tuyendung.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.ObjectMapper;

import vn.tuyendung.backend.auth.dto.AiJobAnalysisRequest;
import vn.tuyendung.backend.auth.dto.AiJobAnalysisResponse;

class AiJobAnalysisClientTest {

    private static final String PATH = "/internal/v1/job-analysis/extract";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private MockRestServiceServer server;
    private AiJobAnalysisClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().requestFactory(new SimpleClientHttpRequestFactory());
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AiJobAnalysisClient(builder.build(), PATH, "secret-token");
    }

    @Test
    void sendsSnakeCasePayloadAndReadsVector() throws Exception {
        List<Double> vector = Collections.nCopies(384, 0.5);
        String body = OBJECT_MAPPER.writeValueAsString(Map.of(
                "skills", List.of("Java", "Spring Boot"),
                "min_experience", 2,
                "job_level", "MID",
                "vector", vector,
                "model", "paraphrase-multilingual-MiniLM-L12-v2",
                "dimension", 384));
        server.expect(requestTo(PATH))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Service-Token", "secret-token"))
                .andExpect(content().string(containsString("\"required_skills\"")))
                .andExpect(content().string(containsString("\"skill_catalog\"")))
                .andExpect(content().string(containsString("\"min_experience\"")))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        AiJobAnalysisResponse response = client.analyze(request());

        assertThat(response.skills()).containsExactly("Java", "Spring Boot");
        assertThat(response.minExperience()).isEqualByComparingTo("2");
        assertThat(response.jobLevel()).isEqualTo("MID");
        assertThat(response.vector()).hasSize(384);
        server.verify();
    }

    @Test
    void rejectsVectorWithWrongDimension() throws Exception {
        String body = OBJECT_MAPPER.writeValueAsString(Map.of(
                "skills", List.of("Java"),
                "vector", List.of(0.1, 0.2, 0.3),
                "dimension", 3));
        server.expect(requestTo(PATH))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.analyze(request()))
                .isInstanceOf(AiJobAnalysisException.class)
                .hasMessageContaining("384");
    }

    @Test
    void throwsWhenAiReturnsServerError() {
        server.expect(requestTo(PATH))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.analyze(request()))
                .isInstanceOf(AiJobAnalysisException.class);
    }

    private static AiJobAnalysisRequest request() {
        return new AiJobAnalysisRequest(
                100L,
                "Lập trình viên Java",
                "Mô tả công việc",
                "Java, Spring Boot",
                List.of("Java"),
                new BigDecimal("2.0"),
                "MID",
                "Hà Nội",
                "FULLTIME",
                "Công nghệ thông tin",
                List.of(new AiJobAnalysisRequest.Skill("Java", List.of("Java SE")))
        );
    }
}
