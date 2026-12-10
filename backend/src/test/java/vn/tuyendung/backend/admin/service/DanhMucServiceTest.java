package vn.tuyendung.backend.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import vn.tuyendung.backend.admin.dto.AdminDanhMucCreateRequest;
import vn.tuyendung.backend.admin.dto.AdminDanhMucUpdateRequest;
import vn.tuyendung.backend.admin.dto.AdminDanhMucDetailResponse;
import vn.tuyendung.backend.admin.dto.AdminDanhMucListItemResponse;
import vn.tuyendung.backend.common.entity.LoaiDanhMuc;
import vn.tuyendung.backend.auth.exception.AuthException;

@ExtendWith(MockitoExtension.class)
class DanhMucServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private ObjectMapper objectMapper;

    private DanhMucService service;

    @BeforeEach
    void setUp() {
        service = new DanhMucService(jdbcTemplate, objectMapper);
    }

    // ----- danh sách -----

    @Test
    void danhSachReturnsAllWhenNoFilter() throws Exception {
        List<AdminDanhMucListItemResponse> items = List.of(
                item(1L, LoaiDanhMuc.INDUSTRY, "Công nghệ thông tin", null, true, null,
                        OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                        OffsetDateTime.parse("2026-12-01T00:00:00Z")));
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(items);

        List<AdminDanhMucListItemResponse> result = service.danhSach(
                null, null, null, null, 0, 20);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).categoryId()).isEqualTo(1L);
        assertThat(result.get(0).type()).isEqualTo(LoaiDanhMuc.INDUSTRY);
        assertThat(result.get(0).name()).isEqualTo("Công nghệ thông tin");
        assertThat(result.get(0).isActive()).isTrue();
    }

    @Test
    void danhSachFiltersByType() throws Exception {
        List<AdminDanhMucListItemResponse> items = List.of(
                item(1L, LoaiDanhMuc.INDUSTRY, "Công nghệ thông tin", null, true, null,
                        OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                        OffsetDateTime.parse("2026-12-01T00:00:00Z")));
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(items);

        List<AdminDanhMucListItemResponse> result = service.danhSach(
                LoaiDanhMuc.INDUSTRY, null, null, null, 0, 20);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).type()).isEqualTo(LoaiDanhMuc.INDUSTRY);
    }

    @Test
    void danhSachFiltersByActive() throws Exception {
        List<AdminDanhMucListItemResponse> items = List.of(
                item(1L, LoaiDanhMuc.INDUSTRY, "Công nghệ thông tin", null, true, null,
                        OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                        OffsetDateTime.parse("2026-12-01T00:00:00Z")));
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(items);

        List<AdminDanhMucListItemResponse> result = service.danhSach(
                null, true, null, null, 0, 20);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).isActive()).isTrue();
    }

    @Test
    void danhSachFiltersByCreatedAtRange() throws Exception {
        List<AdminDanhMucListItemResponse> items = List.of(
                item(1L, LoaiDanhMuc.INDUSTRY, "Công nghệ thông tin", null, true, null,
                        OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                        OffsetDateTime.parse("2026-12-01T00:00:00Z")));
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(items);

        List<AdminDanhMucListItemResponse> result = service.danhSach(
                null, null,
                OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                OffsetDateTime.parse("2026-12-07T00:00:00Z"),
                0, 20);

        assertThat(result).hasSize(1);
    }

    @Test
    void danhSachPassesOnlyPagingParametersWhenNoFilter() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of());

        service.danhSach(null, null, null, null, 0, 20);

        ArgumentCaptor<Object[]> captor = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).query(anyString(), any(RowMapper.class), captor.capture());
        assertThat(captor.getValue()).containsExactly(20, 0);
    }

    @Test
    void danhSachPassesOneParameterPerActiveFilter() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of());

        service.danhSach(LoaiDanhMuc.INDUSTRY, true, null, null, 2, 50);

        ArgumentCaptor<Object[]> captor = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).query(anyString(), any(RowMapper.class), captor.capture());
        assertThat(captor.getValue()).containsExactly("INDUSTRY", true, 50, 100);
    }

    // ----- chi tiết -----

    @Test
    void chiTietReturnsDetailWhenExists() throws Exception {
        AdminDanhMucDetailResponse detail = detail(1L, LoaiDanhMuc.INDUSTRY,
                "Công nghệ thông tin", null, true, null,
                OffsetDateTime.parse("2026-12-01T00:00:00Z"),
                OffsetDateTime.parse("2026-12-01T00:00:00Z"));
        when(jdbcTemplate.queryForObject(anyString(), any(RowMapper.class), anyLong()))
                .thenReturn(detail);

        AdminDanhMucDetailResponse result = service.chiTiet(1L);

        assertThat(result.categoryId()).isEqualTo(1L);
        assertThat(result.type()).isEqualTo(LoaiDanhMuc.INDUSTRY);
        assertThat(result.name()).isEqualTo("Công nghệ thông tin");
        assertThat(result.isActive()).isTrue();
    }

    @Test
    void chiTietThrows404WhenNotFound() {
        when(jdbcTemplate.queryForObject(anyString(), any(RowMapper.class), anyLong()))
                .thenThrow(new EmptyResultDataAccessException(1));

        assertThatThrownBy(() -> service.chiTiet(999L))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_NOT_FOUND");
                    assertThat(authException.getMessage()).isEqualTo("Không tìm thấy danh mục.");
                });
    }

    // ----- tạo -----

    @Test
    void taoReturnsCategoryId() throws Exception {
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(10L);

        Long result = service.tao(new AdminDanhMucCreateRequest(
                "Công nghệ thông tin", LoaiDanhMuc.INDUSTRY, true, null, null));

        assertThat(result).isEqualTo(10L);
    }

    @Test
    void taoThrowsWhenNameBlank() {
        assertThatThrownBy(() -> service.tao(new AdminDanhMucCreateRequest(
                "   ", LoaiDanhMuc.INDUSTRY, true, null, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(authException.getCode()).isEqualTo("AUTH_VALIDATION_ERROR");
                    assertThat(authException.getMessage()).isEqualTo("Vui lòng nhập tên danh mục.");
                });
    }

    @Test
    void taoThrowsWhenNameTooLong() {
        assertThatThrownBy(() -> service.tao(new AdminDanhMucCreateRequest(
                "A".repeat(151), LoaiDanhMuc.INDUSTRY, true, null, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(authException.getCode()).isEqualTo("AUTH_VALIDATION_ERROR");
                    assertThat(authException.getMessage()).isEqualTo("Tên danh mục tối đa 150 ký tự.");
                });
    }

    @Test
    void taoThrowsWhenTypeInvalid() {
        assertThatThrownBy(() -> service.tao(new AdminDanhMucCreateRequest(
                "Test", null, true, null, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_TYPE_INVALID");
                });
    }

    @Test
    void taoThrowsWhenParentNotFound() {
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), anyLong()))
                .thenReturn(null);
        assertThatThrownBy(() -> service.tao(new AdminDanhMucCreateRequest(
                "Con", LoaiDanhMuc.INDUSTRY, true, 999L, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_PARENT_NOT_FOUND");
                });
    }

    @Test
    void taoThrowsWhenParentTypeMismatch() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), eq(1L)))
                .thenReturn(1);
        when(jdbcTemplate.queryForObject(
                eq("SELECT type FROM danh_muc WHERE category_id = ?"),
                eq(String.class), eq(1L)))
                .thenReturn("INDUSTRY");
        assertThatThrownBy(() -> service.tao(new AdminDanhMucCreateRequest(
                "Con", LoaiDanhMuc.SKILL, true, 1L, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_PARENT_TYPE_MISMATCH");
                });
    }

    @Test
    void taoThrowsWhenNameDuplicate() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.tao(new AdminDanhMucCreateRequest(
                "Công nghệ thông tin", LoaiDanhMuc.INDUSTRY, true, null, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_NAME_DUPLICATE");
                });
    }

    @Test
    void taoAcceptsAliases() throws JsonProcessingException {
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(20L);
        when(objectMapper.writeValueAsString(any(List.class)))
                .thenReturn("[\"alias1\",\"alias2\"]");

        Long result = service.tao(new AdminDanhMucCreateRequest(
                "Kỹ năng A", LoaiDanhMuc.SKILL, true, null,
                List.of("alias1", "alias2")));

        assertThat(result).isEqualTo(20L);
    }

    // ----- cập nhật -------

    @Test
    void capNhatUpdatesField() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(1);
        when(jdbcTemplate.update(anyString(), any(Object[].class)))
                .thenReturn(1);

        service.capNhat(1L, new AdminDanhMucUpdateRequest(
                "Công nghệ thông tin Mới", null, null, null, null));

        verify(jdbcTemplate).update(anyString(), any(Object[].class));
    }

    @Test
    void capNhatThrowsWhenNotExists() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(0);

        assertThatThrownBy(() -> service.capNhat(999L,
                new AdminDanhMucUpdateRequest("Tên", null, null, null, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_NOT_FOUND");
                });
    }

    @Test
    void capNhatThrowsWhenNameDuplicate() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(1);
        when(jdbcTemplate.update(anyString(), any(Object[].class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.capNhat(1L,
                new AdminDanhMucUpdateRequest("Tên Trùng", null, null, null, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_NAME_DUPLICATE");
                });
    }

    @Test
    void capNhatThrowsWhenParentNotFound() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(1, 0);

        assertThatThrownBy(() -> service.capNhat(1L,
                new AdminDanhMucUpdateRequest(null, null, null, 999L, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_PARENT_NOT_FOUND");
                });
    }

    @Test
    void capNhatThrowsWhenParentSelf() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(1);

        assertThatThrownBy(() -> service.capNhat(1L,
                new AdminDanhMucUpdateRequest(null, null, null, 1L, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(authException.getCode()).isEqualTo("AUTH_INVALID_REQUEST");
                    assertThat(authException.getMessage()).isEqualTo("Danh mục không thể là cha của chính nó.");
                });
    }

    @Test
    void capNhatThrowsWhenParentTypeMismatch() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(1);
        when(jdbcTemplate.queryForObject(
                anyString(), eq(String.class), anyLong()))
                .thenReturn("INDUSTRY");

        assertThatThrownBy(() -> service.capNhat(1L,
                new AdminDanhMucUpdateRequest(null, LoaiDanhMuc.SKILL, null, 2L, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_PARENT_TYPE_MISMATCH");
                });
    }

    // ----- xóa -----

    @Test
    void xoaDeletesCategory() throws JsonProcessingException {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(1);
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE parent_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(0);
        when(jdbcTemplate.update(
                eq("DELETE FROM danh_muc WHERE category_id = ?"),
                anyLong()))
                .thenReturn(1);

        service.xoa(1L);
    }

    @Test
    void xoaThrowsWhenNotExists() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(0);

        assertThatThrownBy(() -> service.xoa(999L))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_NOT_FOUND");
                });
    }

    @Test
    void xoaThrowsWhenHasChildren() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(1);
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE parent_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(2);

        assertThatThrownBy(() -> service.xoa(1L))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_HAS_CHILDREN");
                });
    }

    @Test
    void xoaThrowsWhenCategoryInUse() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE category_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(1);
        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM danh_muc WHERE parent_id = ?"),
                eq(Integer.class), anyLong()))
                .thenReturn(0);
        when(jdbcTemplate.update(
                eq("DELETE FROM danh_muc WHERE category_id = ?"),
                anyLong()))
                .thenThrow(new DataIntegrityViolationException("fk"));

        assertThatThrownBy(() -> service.xoa(1L))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(authException.getCode()).isEqualTo("DANH_MUC_IN_USE");
                });
    }

    // ----- trợ giúp -----

    private static AdminDanhMucListItemResponse item(Long categoryId,
                                                      LoaiDanhMuc type,
                                                      String name,
                                                      Long parentId,
                                                      boolean isActive,
                                                      List<String> aliases,
                                                      OffsetDateTime createdAt,
                                                      OffsetDateTime updatedAt) {
        return new AdminDanhMucListItemResponse(categoryId, type, name, parentId, isActive, aliases, createdAt, updatedAt);
    }

    private static AdminDanhMucDetailResponse detail(Long categoryId,
                                                      LoaiDanhMuc type,
                                                      String name,
                                                      Long parentId,
                                                      boolean isActive,
                                                      List<String> aliases,
                                                      OffsetDateTime createdAt,
                                                      OffsetDateTime updatedAt) {
        return new AdminDanhMucDetailResponse(categoryId, type, name, parentId, isActive, aliases, createdAt, updatedAt);
    }
}
