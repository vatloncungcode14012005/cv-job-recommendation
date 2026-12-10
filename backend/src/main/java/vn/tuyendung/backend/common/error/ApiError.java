package vn.tuyendung.backend.common.error;

import java.util.List;

public record ApiError(ErrorBody error, String traceId) {

    public record ErrorBody(String code, String message, List<FieldDetail> details) {
    }

    public record FieldDetail(String field, String message) {
    }

    public static ApiError of(String code, String message, List<FieldDetail> details, String traceId) {
        return new ApiError(new ErrorBody(code, message, details == null ? List.of() : details), traceId);
    }

    public static ApiError of(String code, String message, String traceId) {
        return of(code, message, List.of(), traceId);
    }
}
