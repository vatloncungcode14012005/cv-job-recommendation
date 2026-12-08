package vn.tuyendung.backend.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.exception.IndustryNotValidException;
import vn.tuyendung.backend.auth.service.HoSoDaTonTaiException;
import vn.tuyendung.backend.auth.service.HoSoNotFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<ApiError> handleAuthException(AuthException exception) {
        return ResponseEntity
                .status(exception.getStatus())
                .body(new ApiError(exception.getCode(), exception.getMessage()));
    }

    @ExceptionHandler(HoSoNotFoundException.class)
    public ResponseEntity<ApiError> handleHoSoNotFound(HoSoNotFoundException exception) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(new ApiError("HOSO_NOT_FOUND", exception.getMessage()));
    }

    @ExceptionHandler(HoSoDaTonTaiException.class)
    public ResponseEntity<ApiError> handleHoSoDaTonTai(HoSoDaTonTaiException exception) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(new ApiError("HOSO_ALREADY_EXISTS", exception.getMessage()));
    }

    @ExceptionHandler(IndustryNotValidException.class)
    public ResponseEntity<ApiError> handleIndustryNotValid(IndustryNotValidException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ApiError("CONGTY_INDUSTRY_INVALID", exception.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationException(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .findFirst()
                .map(fieldError -> fieldError.getDefaultMessage())
                .orElse("Dữ liệu gửi lên không hợp lệ.");

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ApiError("AUTH_VALIDATION_ERROR", message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableMessage(HttpMessageNotReadableException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ApiError("AUTH_INVALID_REQUEST", "Dữ liệu gửi lên không hợp lệ."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleMaxUploadSize(MaxUploadSizeExceededException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(
                        "CV_FILE_TOO_LARGE",
                        "Chỉ nhận tệp PDF hoặc DOCX, dung lượng tối đa 5 MB."
                ));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiError> handleMissingPart(MissingServletRequestPartException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ApiError("CV_EMPTY_FILE", "Vui lòng chọn tệp CV để tải lên."));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParameter(MissingServletRequestParameterException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(
                        "AUTH_INVALID_REQUEST",
                        "Thiếu tham số bắt buộc: " + exception.getParameterName() + "."
                ));
    }
}
