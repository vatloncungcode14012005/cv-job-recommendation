package vn.tuyendung.backend.candidate.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import vn.tuyendung.backend.candidate.dto.AiExtractionResponse;
import vn.tuyendung.backend.common.dto.SkillCatalogEntry;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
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
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        client = new AiExtractionClient(builder.build(), objectMapper, PATH, "secret-token");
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
    void sendsSkillCatalogAndParsesStructuredExtractionResponse() {
        String json = """
                {
                  "text": "Nguyen Van A - Backend Developer",
                  "page_count": 1,
                  "language": "en",
                  "desired_position": "Backend Developer",
                  "skills": [{"name": "Java", "category_id": 10}],
                  "experiences": [{
                    "title": "Backend Developer",
                    "company": "ACME",
                    "start_date": "2022-03-01",
                    "end_date": null,
                    "description": "Build APIs"
                  }],
                  "educations": [{
                    "school": "HUST",
                    "major": "IT",
                    "degree": "Engineer",
                    "start_date": "2017-01-01",
                    "end_date": "2021-12-01"
                  }]
                }
                """;
        server.expect(requestTo(PATH))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Service-Token", "secret-token"))
                .andExpect(content().string(containsString("skill_catalog")))
                .andExpect(content().string(containsString("Java SE")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        AiExtractionResponse response = client.extract(
                "cv.pdf",
                MediaType.APPLICATION_PDF,
                PDF_BYTES,
                List.of(new SkillCatalogEntry(10L, "Java", List.of("Java SE"))));

        assertThat(response.language()).isEqualTo("en");
        assertThat(response.desiredPosition()).isEqualTo("Backend Developer");
        assertThat(response.skills()).containsExactly(new AiExtractionResponse.ExtractedSkill("Java", 10L));
        assertThat(response.experiences()).hasSize(1);
        assertThat(response.experiences().get(0).startDate()).isEqualTo(LocalDate.of(2022, 3, 1));
        assertThat(response.educations()).hasSize(1);
        assertThat(response.educations().get(0).school()).isEqualTo("HUST");
        server.verify();
    }

    @Test
    void preservesUnsupportedLanguageErrorCodeFromFastApiDetail() {
        String body = """
                {"detail":{"code":"CV_UNSUPPORTED_LANGUAGE","message":"CV không thuộc tiếng Việt hoặc tiếng Anh nên chưa hỗ trợ trích xuất."}}
                """;
        server.expect(requestTo(PATH))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body));

        assertThatThrownBy(() -> client.extract("cv.pdf", MediaType.APPLICATION_PDF, PDF_BYTES, List.of()))
                .isInstanceOf(AiExtractionException.class)
                .satisfies(ex -> {
                    AiExtractionException extractionEx = (AiExtractionException) ex;
                    assertThat(extractionEx.getErrorCode()).isEqualTo("CV_UNSUPPORTED_LANGUAGE");
                    assertThat(extractionEx.getMessage()).contains("tiếng Việt hoặc tiếng Anh");
                });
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
