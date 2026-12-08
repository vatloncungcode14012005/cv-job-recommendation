package vn.tuyendung.backend.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AiExtractionClientTest {

    private static final String PATH = "/internal/v1/cv-analysis/extract";
    private static final byte[] PDF_BYTES = "%PDF-1.4\nnoi dung".getBytes(StandardCharsets.UTF_8);

    private MockRestServiceServer server;
    private AiExtractionClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().requestFactory(new SimpleClientHttpRequestFactory());
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AiExtractionClient(builder.build(), PATH, "secret-token");
    }

    @Test
    void sendsMultipartWithServiceTokenAndReadsText() {
        server.expect(requestTo(PATH))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Service-Token", "secret-token"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.MULTIPART_FORM_DATA))
                .andRespond(withSuccess("{\"text\":\"Noi dung CV\",\"page_count\":2}", MediaType.APPLICATION_JSON));

        String text = client.extractText("cv.pdf", MediaType.APPLICATION_PDF, PDF_BYTES);

        assertThat(text).isEqualTo("Noi dung CV");
        server.verify();
    }

    @Test
    void throwsWhenAiReturnsServerError() {
        server.expect(requestTo(PATH))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> client.extractText("cv.pdf", MediaType.APPLICATION_PDF, PDF_BYTES))
                .isInstanceOf(AiExtractionException.class);
    }

    @Test
    void throwsWhenAiReturnsEmptyText() {
        server.expect(requestTo(PATH))
                .andRespond(withSuccess("{\"text\":\"   \",\"page_count\":1}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.extractText("cv.pdf", MediaType.APPLICATION_PDF, PDF_BYTES))
                .isInstanceOf(AiExtractionException.class)
                .hasMessageContaining("rỗng");
    }
}
