package vn.tuyendung.backend.recommendation.service;

/** Không gọi được hoặc nhận dữ liệu không hợp lệ từ Recommendation Engine (M15). */
public class AiRecommendationException extends RuntimeException {

    public AiRecommendationException(String message) {
        super(message);
    }

    public AiRecommendationException(String message, Throwable cause) {
        super(message, cause);
    }
}
