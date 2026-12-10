package vn.tuyendung.backend.common.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.exception.IndustryNotValidException;
import vn.tuyendung.backend.candidate.service.HoSoDaTonTaiException;
import vn.tuyendung.backend.candidate.service.HoSoNotFoundException;
import vn.tuyendung.backend.common.ratelimit.RateLimitExceededException;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<ApiError> handleAuthException(AuthException exception) {
        return ResponseEntity
                .status(exception.getStatus())
                .body(ApiError.of(exception.getCode(), exception.getMessage(), TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(HoSoNotFoundException.class)
    public ResponseEntity<ApiError> handleHoSoNotFound(HoSoNotFoundException exception) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("HOSO_NOT_FOUND", exception.getMessage(), TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(HoSoDaTonTaiException.class)
    public ResponseEntity<ApiError> handleHoSoDaTonTai(HoSoDaTonTaiException exception) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ApiError.of("HOSO_ALREADY_EXISTS", exception.getMessage(), TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(IndustryNotValidException.class)
    public ResponseEntity<ApiError> handleIndustryNotValid(IndustryNotValidException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of("CONGTY_INDUSTRY_INVALID", exception.getMessage(), TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationException(MethodArgumentNotValidException exception) {
        List<ApiError.FieldDetail> details = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new ApiError.FieldDetail(
                        error.getField(),
                        error.getDefaultMessage() == null ? "Dữ liệu không hợp lệ." : error.getDefaultMessage()))
                .toList();
        String message = details.isEmpty()
                ? "Dữ liệu gửi lên không hợp lệ."
                : details.get(0).message();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of("AUTH_VALIDATION_ERROR", message, details, TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableMessage(HttpMessageNotReadableException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of("AUTH_INVALID_REQUEST", "Dữ liệu gửi lên không hợp lệ.",
                        TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleMaxUploadSize(MaxUploadSizeExceededException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of(
                        "CV_FILE_TOO_LARGE",
                        "Chỉ nhận tệp PDF hoặc DOCX, dung lượng tối đa 5 MB.",
                        TraceIdFilter.currentOrCreateTraceId()
                ));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiError> handleMissingPart(MissingServletRequestPartException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of("CV_EMPTY_FILE", "Vui lòng chọn tệp CV để tải lên.",
                        TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParameter(MissingServletRequestParameterException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of(
                        "AUTH_INVALID_REQUEST",
                        "Thiếu tham số bắt buộc: " + exception.getParameterName() + ".",
                        TraceIdFilter.currentOrCreateTraceId()
                ));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException exception) {
        String message = exception.getMessage() == null || exception.getMessage().isBlank()
                ? "Bạn không có quyền thực hiện thao tác này."
                : exception.getMessage();
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ApiError.of("AUTH_FORBIDDEN", message, TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(NoResourceFoundException exception) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("RESOURCE_NOT_FOUND", "Không tìm thấy đường dẫn yêu cầu.",
                        TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotSupported(HttpRequestMethodNotSupportedException exception) {
        return ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(ApiError.of("METHOD_NOT_ALLOWED", "Phương thức HTTP không được hỗ trợ.",
                        TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of("AUTH_INVALID_REQUEST", "Tham số yêu cầu không hợp lệ.",
                        TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiError> handleRateLimitExceeded(RateLimitExceededException exception) {
        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1L, exception.getRetryAfterSeconds())))
                .body(ApiError.of("RATE_LIMITED", exception.getMessage(), TraceIdFilter.currentOrCreateTraceId()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception exception) {
        String traceId = TraceIdFilter.currentOrCreateTraceId();
        log.error("Unhandled exception [traceId={}]", traceId, exception);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiError.of("INTERNAL_SERVER_ERROR", "Lỗi hệ thống. Vui lòng thử lại sau.", traceId));
    }
}
