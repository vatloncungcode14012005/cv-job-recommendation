package vn.tuyendung.backend.auth.dto;

/**
 * Kỹ năng của tin kèm tên lấy từ {@code danh_muc} để màn hình hiển thị.
 */
public record TinKyNangResponse(Long categoryId, String name, Integer weight) {
}
