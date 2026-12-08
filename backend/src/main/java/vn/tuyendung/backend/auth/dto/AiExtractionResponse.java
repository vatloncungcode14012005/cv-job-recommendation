package vn.tuyendung.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Phản hồi tối thiểu của ai-service cho M10. M42 sẽ mở rộng thêm kỹ năng/kinh nghiệm/học vấn.
 */
public record AiExtractionResponse(
        String text,
        @JsonProperty("page_count") Integer pageCount
) {
}
