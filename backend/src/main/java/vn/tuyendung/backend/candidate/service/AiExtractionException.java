package vn.tuyendung.backend.candidate.service;

/**
 * Lỗi khi gọi dịch vụ AI (không kết nối được, timeout, phản hồi không hợp lệ hoặc bị từ chối).
 */
public class AiExtractionException extends RuntimeException {

    private final String errorCode;

    public AiExtractionException(String message, Throwable cause) {
        this(null, message, cause);
    }

    public AiExtractionException(String message) {
        this(null, message, null);
    }

    public AiExtractionException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
