package vn.tuyendung.backend.recommendation.service;

public class AiEmbeddingException extends RuntimeException {

    public AiEmbeddingException(String message, Throwable cause) {
        super(message, cause);
    }

    public AiEmbeddingException(String message) {
        super(message);
    }
}
