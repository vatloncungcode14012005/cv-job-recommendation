package vn.tuyendung.backend.auth.dto;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Kết quả ai-service cho phân tích tin (M27): yêu cầu kỹ năng trích được,
 * kinh nghiệm/cấp bậc và vector 384 chiều của tin.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AiJobAnalysisResponse(
        List<String> skills,
        BigDecimal minExperience,
        String jobLevel,
        List<Double> vector,
        String model,
        Integer dimension
) {
}
