package vn.tuyendung.backend.recommendation.service;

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
import java.time.LocalDate;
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

import vn.tuyendung.backend.recommendation.dto.AiRecommendationRequest;
import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;

class AiRecommendationClientTest {

    private static final String PATH = "/internal/v1/recommendations/candidate";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper().findAndRegisterModules();

    private MockRestServiceServer server;
    private AiRecommendationClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().requestFactory(new SimpleClientHttpRequestFactory());
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AiRecommendationClient(builder.build(), PATH, "secret-token");
    }

    @Test
    void sendsSnakeCasePayloadAndReadsScoredItems() throws Exception {
        String body = OBJECT_MAPPER.writeValueAsString(Map.of(
                "alpha", 0.4,
                "beta", 0.4,
                "gamma", 0.2,
                "items", List.of(Map.of(
                        "job_id", 5,
                        "score", 92.4,
                        "sim_semantic", 0.81,
                        "sim_skill", 0.75,
                        "match_experience", 1.0,
                        "soft_factor", 1.0,
                        "matched_skills", List.of("Java"),
                        "missing_skills", List.of("Docker")))));
        server.expect(requestTo(PATH))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Service-Token", "secret-token"))
                .andExpect(content().string(containsString("\"sim_semantic\"")))
                .andExpect(content().string(containsString("\"desired_salary_min\"")))
                .andExpect(content().string(containsString("\"category_id\"")))
                .andExpect(content().string(containsString("\"as_of\"")))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        AiRecommendationResponse response = client.recommend(request());

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).jobId()).isEqualTo(5L);
        assertThat(response.items().get(0).score()).isEqualByComparingTo("92.4");
        assertThat(response.items().get(0).matchedSkills()).containsExactly("Java");
        assertThat(response.items().get(0).missingSkills()).containsExactly("Docker");
        server.verify();
    }

    @Test
    void rejectsResponseWithoutItems() throws Exception {
        String body = OBJECT_MAPPER.writeValueAsString(Map.of(
                "alpha", 0.4, "beta", 0.4, "gamma", 0.2));
        server.expect(requestTo(PATH))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.recommend(request()))
                .isInstanceOf(AiRecommendationException.class)
                .hasMessageContaining("danh sách");
    }

    @Test
    void rejectsScoreOutsideRange() throws Exception {
        String body = OBJECT_MAPPER.writeValueAsString(Map.of(
                "items", List.of(Map.of("job_id", 5, "score", 120))));
        server.expect(requestTo(PATH))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.recommend(request()))
                .isInstanceOf(AiRecommendationException.class)
                .hasMessageContaining("0–100");
    }

    @Test
    void throwsWhenAiReturnsServerErrorAfterSingleRetry() {
        server.expect(requestTo(PATH))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(PATH))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.recommend(request()))
                .isInstanceOf(AiRecommendationException.class);
        server.verify();
    }

    @Test
    void retriesOnceOnTransient5xxThenSucceeds() throws Exception {
        String body = OBJECT_MAPPER.writeValueAsString(Map.of(
                "alpha", 0.4, "beta", 0.4, "gamma", 0.2,
                "items", List.of(Map.of("job_id", 5, "score", 88.0))));
        server.expect(requestTo(PATH))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(PATH))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        AiRecommendationResponse response = client.recommend(request());

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).score()).isEqualByComparingTo("88.0");
        server.verify();
    }

    @Test
    void doesNotRetryOn4xxClientError() {
        server.expect(requestTo(PATH))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> client.recommend(request()))
                .isInstanceOf(AiRecommendationException.class);
        server.verify();
    }

    private static AiRecommendationRequest request() {
        return new AiRecommendationRequest(
                new AiRecommendationRequest.Profile(
                        7L,
                        "Hà Nội",
                        20_000_000L,
                        "FULLTIME",
                        List.of(new AiRecommendationRequest.Skill(1L, "Java")),
                        List.of(new AiRecommendationRequest.Experience(
                                LocalDate.of(2020, 1, 1), null))),
                List.of(new AiRecommendationRequest.Job(
                        5L,
                        0.8,
                        new BigDecimal("2.0"),
                        "MID",
                        "Hà Nội",
                        new BigDecimal("30000000"),
                        "FULLTIME",
                        List.of(new AiRecommendationRequest.JobSkill(1L, "Java", 3)))),
                new BigDecimal("0.40"),
                new BigDecimal("0.40"),
                new BigDecimal("0.20"),
                LocalDate.of(2026, 12, 7));
    }
}
