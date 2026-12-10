package vn.tuyendung.backend.recommendation.dto;

import java.util.List;

public record AiEmbeddingResponse(
        List<Double> vector,
        String model,
        Integer dimension
) {
}
