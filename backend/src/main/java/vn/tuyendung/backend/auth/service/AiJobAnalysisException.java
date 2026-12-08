package vn.tuyendung.backend.auth.service;

/** Lỗi gọi ai-service khi phân tích tin (M27); không làm hỏng luồng duyệt tin. */
public class AiJobAnalysisException extends RuntimeException {

    public AiJobAnalysisException(String message) {
        super(message);
    }

    public AiJobAnalysisException(String message, Throwable cause) {
        super(message, cause);
    }
}
