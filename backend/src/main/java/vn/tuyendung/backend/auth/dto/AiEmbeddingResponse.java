package vn.tuyendung.backend.auth.dto;

import java.util.List;

public record AiEmbeddingResponse(
        List<Double> vector,
        String model,
        Integer dimension
) {
}
