package vn.tuyendung.backend.admin.service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.admin.dto.AdminCategoryPageResponse;
import vn.tuyendung.backend.admin.dto.AdminDanhMucCreateRequest;
import vn.tuyendung.backend.admin.dto.AdminDanhMucUpdateRequest;
import vn.tuyendung.backend.admin.dto.AdminDanhMucListItemResponse;
import vn.tuyendung.backend.admin.dto.AdminDanhMucDetailResponse;
import vn.tuyendung.backend.common.entity.LoaiDanhMuc;
import vn.tuyendung.backend.auth.exception.AuthException;

@Service
@Slf4j
@RequiredArgsConstructor
public class DanhMucService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    // ---------- danh sách ----------

    @Transactional(readOnly = true)
    public List<AdminDanhMucListItemResponse> danhSach(
            LoaiDanhMuc type,
            Boolean onlyActive,
            OffsetDateTime from,
            OffsetDateTime to,
            int page,
            int size) {

        int soTrang = Math.max(page, 0);
        int kichThuoc = size <= 0 ? 20 : Math.min(size, 100);
        int offset = soTrang * kichThuoc;

        StringBuilder sql = new StringBuilder()
                .append("SELECT category_id, type, name, parent_id, is_active, aliases, created_at, updated_at")
                .append(" FROM danh_muc")
                .append(" WHERE 1=1");
        List<Object> thamSo = new ArrayList<>(6);

        if (type != null) {
            // PostgreSQL: so sánh cột ENUM với tham số varchar cần ép cột về text
            sql.append(" AND type::text = ?");
            thamSo.add(type.name());
        }
        if (onlyActive != null) {
            sql.append(" AND is_active = ?");
            thamSo.add(onlyActive);
        }
        if (from != null) {
            sql.append(" AND created_at >= ?");
            thamSo.add(from);
        }
        if (to != null) {
            sql.append(" AND created_at <= ?");
            thamSo.add(to);
        }

        sql.append(" ORDER BY category_id ASC LIMIT ? OFFSET ?");
        thamSo.add(kichThuoc);
        thamSo.add(offset);

        return jdbcTemplate.query(
                sql.toString(),
                (rs, rowNum) -> mapRowToItem(rs),
                thamSo.toArray());
    }

    @Transactional(readOnly = true)
    public AdminCategoryPageResponse danhSachPhanTrang(
            LoaiDanhMuc type,
            Boolean onlyActive,
            OffsetDateTime from,
            OffsetDateTime to,
            int page,
            int size) {
        int soTrang = Math.max(page, 0);
        int kichThuoc = size <= 0 ? 20 : Math.min(size, 100);
        List<AdminDanhMucListItemResponse> items = danhSach(type, onlyActive, from, to, soTrang, kichThuoc);

        StringBuilder countSql = new StringBuilder("SELECT COUNT(*) FROM danh_muc WHERE 1=1");
        List<Object> thamSo = new ArrayList<>(4);
        if (type != null) {
            countSql.append(" AND type::text = ?");
            thamSo.add(type.name());
        }
        if (onlyActive != null) {
            countSql.append(" AND is_active = ?");
            thamSo.add(onlyActive);
        }
        if (from != null) {
            countSql.append(" AND created_at >= ?");
            thamSo.add(from);
        }
        if (to != null) {
            countSql.append(" AND created_at <= ?");
            thamSo.add(to);
        }
        Long totalObj = jdbcTemplate.queryForObject(countSql.toString(), Long.class, thamSo.toArray());
        long total = totalObj == null ? 0L : totalObj;
        int totalPages = kichThuoc == 0 ? 0 : (int) ((total + kichThuoc - 1) / kichThuoc);
        return new AdminCategoryPageResponse(items, soTrang, kichThuoc, total, totalPages);
    }

    @Transactional(readOnly = true)
    public List<AdminDanhMucListItemResponse> danhSachCongKhai(LoaiDanhMuc type) {
        return danhSach(type, Boolean.TRUE, null, null, 0, 100);
    }

    private AdminDanhMucListItemResponse mapRowToItem(
            java.sql.ResultSet rs) throws java.sql.SQLException {
        return new AdminDanhMucListItemResponse(
                rs.getLong("category_id"),
                LoaiDanhMuc.valueOf(rs.getString("type")),
                rs.getString("name"),
                rs.getObject("parent_id") == null ? null : rs.getLong("parent_id"),
                rs.getBoolean("is_active"),
                readAliases(rs),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class));
    }

    // ---------- chi tiết ----------

    @Transactional(readOnly = true)
    public AdminDanhMucDetailResponse chiTiet(Long categoryId) {
        try {
            return jdbcTemplate.queryForObject(
                    "SELECT category_id, type, name, parent_id, is_active, aliases, "
                            + "created_at, updated_at FROM danh_muc WHERE category_id = ?",
                    (rs, rowNum) -> mapRowToDetail(rs),
                    categoryId);
        } catch (EmptyResultDataAccessException e) {
            throw new AuthException(HttpStatus.NOT_FOUND,
                    "DANH_MUC_NOT_FOUND",
                    "Không tìm thấy danh mục.");
        }
    }

    private AdminDanhMucDetailResponse mapRowToDetail(
            java.sql.ResultSet rs) throws java.sql.SQLException {
        return new AdminDanhMucDetailResponse(
                rs.getLong("category_id"),
                LoaiDanhMuc.valueOf(rs.getString("type")),
                rs.getString("name"),
                rs.getObject("parent_id") == null ? null : rs.getLong("parent_id"),
                rs.getBoolean("is_active"),
                readAliases(rs),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class));
    }

    // ---------- tạo ----------

    @Transactional
    public Long tao(AdminDanhMucCreateRequest request) {
        if (request.name() == null || request.name().isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "AUTH_VALIDATION_ERROR",
                    "Vui lòng nhập tên danh mục.");
        }

        String name = request.name().trim();
        if (name.length() > 150) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "AUTH_VALIDATION_ERROR",
                    "Tên danh mục tối đa 150 ký tự.");
        }

        validateType(request.type());

        // Cột is_active NOT NULL DEFAULT TRUE: không truyền null xuống câu INSERT
        Boolean onlyActive = request.isActive() == null ? Boolean.TRUE : request.isActive();
        Long parentId = request.parentId();

        if (parentId != null && !danhMucTonTai(parentId)) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "DANH_MUC_PARENT_NOT_FOUND",
                    "Danh mục cha không tồn tại.");
        }
        if (parentId != null) {
            LoaiDanhMuc parentType = loaiDanhMucById(parentId);
            if (!parentType.equals(request.type())) {
                throw new AuthException(HttpStatus.BAD_REQUEST,
                        "DANH_MUC_PARENT_TYPE_MISMATCH",
                        "Danh mục cha phải cùng loại với danh mục con.");
            }
        }

        String aliasesJson = serializeAliases(request.aliases());

        try {
            Long categoryId = jdbcTemplate.queryForObject(
                    "INSERT INTO danh_muc (type, name, parent_id, is_active, aliases, "
                            + "created_at, updated_at) "
                            + "VALUES (CAST(? AS loai_danh_muc), ?, ?, ?, CAST(? AS jsonb), "
                            + "CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) "
                            + "RETURNING category_id",
                    Long.class,
                    request.type().name(), name, parentId, onlyActive, aliasesJson);
            log.info("M39 tạo danh mục category_id={} type={} name={}", categoryId,
                    request.type(), name);
            return categoryId;
        } catch (DataIntegrityViolationException e) {
            throw new AuthException(HttpStatus.CONFLICT,
                    "DANH_MUC_NAME_DUPLICATE",
                    "Tên danh mục này đã tồn tại cho loại đã chọn.");
        }
    }

    // ---------- cập nhật ----------

    @Transactional
    public void capNhat(Long categoryId, AdminDanhMucUpdateRequest request) {
        if (!danhMucTonTai(categoryId)) {
            throw new AuthException(HttpStatus.NOT_FOUND,
                    "DANH_MUC_NOT_FOUND",
                    "Không tìm thấy danh mục.");
        }

        if (request.name() != null && request.name().isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "AUTH_VALIDATION_ERROR",
                    "Vui lòng nhập tên danh mục.");
        }

        String name = request.name() != null ? request.name().trim() : null;
        if (name != null && name.length() > 150) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "AUTH_VALIDATION_ERROR",
                    "Tên danh mục tối đa 150 ký tự.");
        }

        LoaiDanhMuc type = request.type();
        if (type != null) {
            validateType(type);
        }

        Long parentId = request.parentId();
        if (parentId != null && !danhMucTonTai(parentId)) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "DANH_MUC_PARENT_NOT_FOUND",
                    "Danh mục cha không tồn tại.");
        }
        if (parentId != null && parentId.equals(categoryId)) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "AUTH_INVALID_REQUEST",
                    "Danh mục không thể là cha của chính nó.");
        }
        if (parentId != null && type != null) {
            LoaiDanhMuc parentType = loaiDanhMucById(parentId);
            if (!parentType.equals(type)) {
                throw new AuthException(HttpStatus.BAD_REQUEST,
                        "DANH_MUC_PARENT_TYPE_MISMATCH",
                        "Danh mục cha phải cùng loại với danh mục con.");
            }
        }

        Boolean onlyActive = request.isActive();
        String aliasesJson = serializeAliases(request.aliases());

        try {
            updateColumns(categoryId, type, name, parentId, onlyActive, aliasesJson);
        } catch (DataIntegrityViolationException e) {
            throw new AuthException(HttpStatus.CONFLICT,
                    "DANH_MUC_NAME_DUPLICATE",
                    "Tên danh mục này đã tồn tại cho loại đã chọn.");
        }

        log.info("M39 cập nhật danh mục category_id={}", categoryId);
    }

    private void updateColumns(Long categoryId, LoaiDanhMuc type, String name,
                                Long parentId, Boolean onlyActive, String aliasesJson) {
        jdbcTemplate.update(
                "UPDATE danh_muc SET "
                        + "type = COALESCE(CAST(? AS loai_danh_muc), type), "
                        + "name = COALESCE(?, name), "
                        + "parent_id = COALESCE(?, parent_id), "
                        + "is_active = COALESCE(?, is_active), "
                        + "aliases = COALESCE(CAST(? AS jsonb), aliases), "
                        + "updated_at = CURRENT_TIMESTAMP "
                        + "WHERE category_id = ?",
                type == null ? null : type.name(),
                name,
                parentId,
                onlyActive,
                aliasesJson,
                categoryId);
    }

    // ---------- xóa ----------

    @Transactional
    public void xoa(Long categoryId) {
        if (!danhMucTonTai(categoryId)) {
            throw new AuthException(HttpStatus.NOT_FOUND,
                    "DANH_MUC_NOT_FOUND",
                    "Không tìm thấy danh mục.");
        }

        int conPhu = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM danh_muc WHERE parent_id = ?",
                Integer.class, categoryId);
        if (conPhu > 0) {
            throw new AuthException(HttpStatus.CONFLICT,
                    "DANH_MUC_HAS_CHILDREN",
                    "Danh mục có con, không thể xóa.");
        }

        try {
            jdbcTemplate.update("DELETE FROM danh_muc WHERE category_id = ?", categoryId);
        } catch (DataIntegrityViolationException e) {
            throw new AuthException(HttpStatus.CONFLICT,
                    "DANH_MUC_IN_USE",
                    "Danh mục đang được sử dụng, không thể xóa. Hãy ẩn danh mục thay vì xóa.");
        }
        log.info("M39 xóa danh mục category_id={}", categoryId);
    }

    // ---------- hỗ trợ ----------

    private LoaiDanhMuc loaiDanhMucById(Long categoryId) {
        String typeName = jdbcTemplate.queryForObject(
                "SELECT type FROM danh_muc WHERE category_id = ?",
                String.class, categoryId);
        if (typeName == null) {
            return null;
        }
        return LoaiDanhMuc.valueOf(typeName);
    }

    private boolean danhMucTonTai(Long categoryId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM danh_muc WHERE category_id = ?",
                Integer.class, categoryId);
        return count != null && count > 0;
    }

    private void validateType(LoaiDanhMuc type) {
        if (type != LoaiDanhMuc.INDUSTRY && type != LoaiDanhMuc.SKILL) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "DANH_MUC_TYPE_INVALID",
                    "Loại danh mục không hợp lệ (chỉ chấp nhận INDUSTRY hoặc SKILL).");
        }
    }

    private String serializeAliases(List<String> aliases) {
        if (aliases == null || aliases.isEmpty()) {
            return null;
        }
        for (String alias : aliases) {
            if (alias == null) {
                throw new AuthException(HttpStatus.BAD_REQUEST,
                        "AUTH_INVALID_REQUEST",
                        "Một alias không được là null.");
            }
            if (alias.isBlank()) {
                throw new AuthException(HttpStatus.BAD_REQUEST,
                        "AUTH_INVALID_REQUEST",
                        "Một alias không được để trống.");
            }
        }
        try {
            return objectMapper.writeValueAsString(aliases);
        } catch (Exception e) {
            throw new AuthException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "DANH_MUC_ALIASES_SERIALIZE_FAILED",
                    "Không serialize được aliases.");
        }
    }

    private List<String> readAliases(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        String raw = rs.getString("aliases");
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(
                    raw,
                    objectMapper.getTypeFactory()
                            .constructCollectionType(List.class, String.class));
        } catch (JsonParseException | MismatchedInputException e) {
            log.warn("Dữ liệu aliases không hợp lệ tại category_id={} — trả rỗng",
                    rs.getLong("category_id"));
            return List.of();
        } catch (Exception e) {
            throw new AuthException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "DANH_MUC_ALIASES_READ_FAILED",
                    "Không đọc được aliases.");
        }
    }
}
