package vn.tuyendung.backend.recommendation.repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * M32/FR-23 — truy vấn pgvector cho hướng tin → ứng viên: lấy vector của tin và Top-N hồ sơ
 * gần nhất đang bật hiển thị (BR-05), kèm dữ liệu hồ sơ để chấm điểm. Chỉ đọc bằng JDBC vì
 * {@code embedding.vector} là kiểu pgvector.
 */
@Repository
public class CandidateRecommendationRepository {

    private static final String SELECT_JOB_VECTOR = """
            SELECT e.vector::text
            FROM embedding e
            WHERE e.job_id = ?
            """;

    /**
     * Top-N hồ sơ gần vector tin nhất. Lọc cứng BR-05: hồ sơ đang bật hiển thị và đã xác nhận
     * (có vector); điều kiện {@code e.profile_id IS NOT NULL} khớp partial HNSW index.
     */
    private static final String SELECT_TOP_PROFILES = """
            SELECT e.profile_id,
                   1 - (e.vector <=> CAST(? AS vector)) AS similarity
            FROM embedding e
            JOIN ho_so_ung_vien p ON p.profile_id = e.profile_id
            WHERE e.profile_id IS NOT NULL
              AND p.deleted_at IS NULL
              AND p.visibility_flag = TRUE
              AND p.profile_status = 'CONFIRMED'
            ORDER BY e.vector <=> CAST(? AS vector)
            LIMIT ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public CandidateRecommendationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<String> findJobVectorLiteral(Long jobId) {
        List<String> literals = jdbcTemplate.query(
                SELECT_JOB_VECTOR,
                (resultSet, rowNum) -> resultSet.getString(1),
                jobId);
        return literals.stream().findFirst();
    }

    public List<ProfileCandidate> findTopProfiles(String jobVectorLiteral, int limit) {
        return jdbcTemplate.query(
                SELECT_TOP_PROFILES,
                (resultSet, rowNum) -> new ProfileCandidate(
                        resultSet.getLong("profile_id"),
                        resultSet.getDouble("similarity")),
                jobVectorLiteral,
                jobVectorLiteral,
                limit);
    }

    public List<ProfileData> findProfiles(List<Long> profileIds) {
        if (profileIds == null || profileIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT profile_id, full_name, desired_position, location,
                       desired_salary_min, work_type
                FROM ho_so_ung_vien
                WHERE profile_id IN (%s)
                """.formatted(placeholders(profileIds.size()));
        return jdbcTemplate.query(
                sql,
                (resultSet, rowNum) -> new ProfileData(
                        resultSet.getLong("profile_id"),
                        resultSet.getString("full_name"),
                        resultSet.getString("desired_position"),
                        resultSet.getString("location"),
                        toLong(resultSet.getBigDecimal("desired_salary_min")),
                        resultSet.getString("work_type")),
                profileIds.toArray());
    }

    public List<ProfileSkill> findSkills(List<Long> profileIds) {
        if (profileIds == null || profileIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT profile_id, category_id, skill_name
                FROM ky_nang_ung_vien
                WHERE profile_id IN (%s)
                ORDER BY profile_id, skill_name
                """.formatted(placeholders(profileIds.size()));
        return jdbcTemplate.query(
                sql,
                (resultSet, rowNum) -> new ProfileSkill(
                        resultSet.getLong("profile_id"),
                        toLong(resultSet.getBigDecimal("category_id")),
                        resultSet.getString("skill_name")),
                profileIds.toArray());
    }

    public List<ProfileExperience> findExperiences(List<Long> profileIds) {
        if (profileIds == null || profileIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT profile_id, start_date, end_date
                FROM kinh_nghiem
                WHERE profile_id IN (%s)
                ORDER BY profile_id, start_date
                """.formatted(placeholders(profileIds.size()));
        return jdbcTemplate.query(
                sql,
                (resultSet, rowNum) -> new ProfileExperience(
                        resultSet.getLong("profile_id"),
                        toLocalDate(resultSet, "start_date"),
                        toLocalDate(resultSet, "end_date")),
                profileIds.toArray());
    }

    private static String placeholders(int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    private static Long toLong(BigDecimal value) {
        return value == null ? null : value.longValue();
    }

    private static LocalDate toLocalDate(ResultSet resultSet, String column) throws SQLException {
        Date value = resultSet.getDate(column);
        return value == null ? null : value.toLocalDate();
    }

    public record ProfileCandidate(Long profileId, double similarity) {
    }

    public record ProfileData(
            Long profileId,
            String fullName,
            String desiredPosition,
            String location,
            Long desiredSalaryMin,
            String workType
    ) {
    }

    public record ProfileSkill(Long profileId, Long categoryId, String name) {
    }

    public record ProfileExperience(Long profileId, LocalDate startDate, LocalDate endDate) {
    }
}
