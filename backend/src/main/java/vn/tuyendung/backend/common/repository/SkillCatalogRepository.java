package vn.tuyendung.backend.common.repository;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import vn.tuyendung.backend.common.dto.SkillCatalogEntry;

/**
 * Đọc danh mục kỹ năng ({@code danh_muc} với {@code type = 'SKILL'}) cùng aliases JSONB
 * để ai-service nhận diện tên gọi khác khi phân tích tin (M27/FR-15).
 */
@Repository
public class SkillCatalogRepository {

    private static final Logger log = LoggerFactory.getLogger(SkillCatalogRepository.class);

    private static final String SELECT_ACTIVE_SKILLS = """
            SELECT category_id, name, aliases::text
            FROM danh_muc
            WHERE type = 'SKILL' AND is_active = TRUE
            ORDER BY category_id
            """;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public SkillCatalogRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public List<SkillCatalogEntry> findActiveSkills() {
        return jdbcTemplate.query(SELECT_ACTIVE_SKILLS, (resultSet, rowNum) -> new SkillCatalogEntry(
                resultSet.getLong("category_id"),
                resultSet.getString("name"),
                parseAliases(resultSet.getString("aliases"))
        ));
    }

    /** Tên của một mục trong {@code danh_muc} (dùng cho ngành nghề của tin). */
    public String findNameById(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        List<String> names = jdbcTemplate.query(
                "SELECT name FROM danh_muc WHERE category_id = ?",
                (resultSet, rowNum) -> resultSet.getString("name"),
                categoryId);
        return names.isEmpty() ? null : names.get(0);
    }

    private List<String> parseAliases(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(rawJson, new TypeReference<List<String>>() {
            });
        } catch (Exception exception) {
            log.warn("Bỏ qua aliases không hợp lệ trong danh_muc: {}", rawJson);
            return List.of();
        }
    }
}
