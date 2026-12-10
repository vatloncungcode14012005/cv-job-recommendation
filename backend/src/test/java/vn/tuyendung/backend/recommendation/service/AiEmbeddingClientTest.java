package vn.tuyendung.backend.recommendation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import vn.tuyendung.backend.recommendation.dto.AiEmbeddingResponse;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AiEmbeddingClientTest {

    private static final String PATH = "/internal/v1/embeddings/profile";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private MockRestServiceServer server;
    private AiEmbeddingClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().requestFactory(new SimpleClientHttpRequestFactory());
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AiEmbeddingClient(builder.build(), PATH, "secret-token");
    }

    @Test
    void sendsTextAndReadsVector() throws Exception {
        List<Double> vector = Collections.nCopies(384, 0.25);
        String body = OBJECT_MAPPER.writeValueAsString(Map.of(
                "vector", vector,
                "model", "paraphrase-multilingual-MiniLM-L12-v2",
                "dimension", 384));
        server.expect(requestTo(PATH))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Service-Token", "secret-token"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        AiEmbeddingResponse response = client.embed("Ky nang: Java");

        assertThat(response.vector()).hasSize(384);
        assertThat(response.model()).isEqualTo("paraphrase-multilingual-MiniLM-L12-v2");
        server.verify();
    }

    @Test
    void rejectsVectorWithWrongDimension() throws Exception {
        String body = OBJECT_MAPPER.writeValueAsString(Map.of(
                "vector", List.of(0.1, 0.2, 0.3),
                "dimension", 3));
        server.expect(requestTo(PATH))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.embed("text"))
                .isInstanceOf(AiEmbeddingException.class)
                .hasMessageContaining("384");
    }

    @Test
    void throwsWhenAiReturnsServerError() {
        server.expect(requestTo(PATH))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.embed("text"))
                .isInstanceOf(AiEmbeddingException.class);
    }
}
