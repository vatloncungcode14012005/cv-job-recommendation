package vn.tuyendung.backend.auth.service;

/**
 * Lỗi khi gọi dịch vụ AI (không kết nối được, timeout, phản hồi không hợp lệ).
 */
public class AiExtractionException extends RuntimeException {

    public AiExtractionException(String message, Throwable cause) {
        super(message, cause);
    }

    public AiExtractionException(String message) {
        super(message);
    }
}
