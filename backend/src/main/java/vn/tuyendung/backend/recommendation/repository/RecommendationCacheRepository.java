package vn.tuyendung.backend.recommendation.repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * M17/FR-24 — cache Top-10 gợi ý trong {@code ket_qua_goi_y}. Mỗi bản ghi có hạn
 * {@code expires_at}: chỉ bản ghi còn hạn mới được dùng, bản ghi hết hạn được giữ lại
 * để đối chiếu lịch sử (M7). Đọc bằng JDBC để ghi JSONB và upsert theo
 * {@code uq_ket_qua_goi_y (profile_id, job_id)}.
 */
@Repository
public class RecommendationCacheRepository {

    /**
     * Bản ghi còn hạn của hồ sơ, chỉ giữ tin còn đủ điều kiện gợi ý (BR-04, còn hạn nộp,
     * chưa ứng tuyển) để cache không hiển thị tin đã đóng/hết hạn/đã ứng tuyển.
     */
    private static final String SELECT_VALID = """
            SELECT k.job_id, k.score, k.matched_skills::text AS matched_skills,
                   k.missing_skills::text AS missing_skills
            FROM ket_qua_goi_y k
            JOIN tin_tuyen_dung t ON t.job_id = k.job_id
            WHERE k.profile_id = ?
              AND k.expires_at IS NOT NULL
              AND k.expires_at > ?
              AND t.status = 'APPROVED'
              AND t.deadline IS NOT NULL
              AND t.deadline >= CURRENT_DATE
              AND NOT EXISTS (
                  SELECT 1
                  FROM ho_so_ung_tuyen a
                  WHERE a.job_id = t.job_id
                    AND a.profile_id = k.profile_id
                    AND a.status <> 'WITHDRAWN'
              )
            ORDER BY k.score DESC, k.job_id
            LIMIT ?
            """;

    /**
     * Điểm và kỹ năng gần nhất đã chấm cho một tin, dùng để chốt snapshot khi ứng tuyển
     * (M18). Không lọc hạn: hồ sơ ứng tuyển cần đúng kết quả ứng viên đã thấy, kể cả khi
     * cache đã hết hạn.
     */
    private static final String SELECT_LATEST_FOR_JOB = """
            SELECT job_id, score, matched_skills::text AS matched_skills,
                   missing_skills::text AS missing_skills
            FROM ket_qua_goi_y
            WHERE profile_id = ? AND job_id = ?
            ORDER BY updated_at DESC, rec_id DESC
            LIMIT 1
            """;

    private static final String EXPIRE_PROFILE = """
            UPDATE ket_qua_goi_y
               SET expires_at = ?, updated_at = ?
             WHERE profile_id = ?
               AND (expires_at IS NULL OR expires_at > ?)
            """;

    private static final String EXPIRE_ALL = """
            UPDATE ket_qua_goi_y
               SET expires_at = ?, updated_at = ?
             WHERE expires_at IS NULL OR expires_at > ?
            """;

    private static final String UPSERT = """
            INSERT INTO ket_qua_goi_y
                (profile_id, job_id, score, matched_skills, missing_skills,
                 model_version, expires_at, created_at, updated_at)
            VALUES (?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), ?, ?, ?, ?)
            ON CONFLICT (profile_id, job_id) DO UPDATE
               SET score = EXCLUDED.score,
                   matched_skills = EXCLUDED.matched_skills,
                   missing_skills = EXCLUDED.missing_skills,
                   model_version = EXCLUDED.model_version,
                   expires_at = EXCLUDED.expires_at,
                   updated_at = EXCLUDED.updated_at
            """;

    private static final String SELECT_LATEST_META = """
            SELECT MAX(updated_at) AS generated_at,
                   MAX(expires_at) AS expires_at,
                   COUNT(*) FILTER (WHERE expires_at IS NOT NULL AND expires_at > ?) AS valid_count
            FROM ket_qua_goi_y
            WHERE profile_id = ?
            """;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public RecommendationCacheRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public Optional<CachedRecommendation> findLatestFor(Long profileId, Long jobId) {
        if (profileId == null || jobId == null) {
            return Optional.empty();
        }
        List<CachedRecommendation> rows = jdbcTemplate.query(
                SELECT_LATEST_FOR_JOB,
                (resultSet, rowNum) -> new CachedRecommendation(
                        resultSet.getLong("job_id"),
                        resultSet.getBigDecimal("score"),
                        readSkills(resultSet.getString("matched_skills")),
                        readSkills(resultSet.getString("missing_skills"))),
                profileId,
                jobId);
        return rows.stream().findFirst();
    }

    public List<CachedRecommendation> findValid(Long profileId, OffsetDateTime now, int limit) {
        if (profileId == null || limit <= 0) {
            return List.of();
        }
        return jdbcTemplate.query(
                SELECT_VALID,
                (resultSet, rowNum) -> new CachedRecommendation(
                        resultSet.getLong("job_id"),
                        resultSet.getBigDecimal("score"),
                        readSkills(resultSet.getString("matched_skills")),
                        readSkills(resultSet.getString("missing_skills"))),
                profileId,
                now,
                limit);
    }

    /**
     * Ghi đè cache của hồ sơ: hết hạn các bản ghi cũ rồi upsert Top mới. Chạy trong một
     * transaction để không đọc phải danh sách nửa cũ nửa mới.
     */
    @Transactional
    public void replace(Long profileId,
                        String modelVersion,
                        List<CachedRecommendation> recommendations,
                        OffsetDateTime expiresAt,
                        OffsetDateTime now) {
        jdbcTemplate.update(EXPIRE_PROFILE, now, now, profileId, now);
        if (recommendations == null || recommendations.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(UPSERT, recommendations, recommendations.size(), (statement, item) -> {
            statement.setLong(1, profileId);
            statement.setLong(2, item.jobId());
            statement.setBigDecimal(3, item.score());
            statement.setString(4, writeSkills(item.matchedSkills()));
            statement.setString(5, writeSkills(item.missingSkills()));
            statement.setString(6, modelVersion);
            statement.setObject(7, expiresAt);
            statement.setObject(8, now);
            statement.setObject(9, now);
        });
    }

    /**
     * Hết hạn toàn bộ cache khi có tin mới được duyệt và phân tích xong (FR-24):
     * lần xem gợi ý tiếp theo sẽ tính lại để bao gồm tin mới.
     */
    public int expireAll(OffsetDateTime now) {
        return jdbcTemplate.update(EXPIRE_ALL, now, now, now);
    }

    public Optional<CacheMeta> findLatestMeta(Long profileId, OffsetDateTime now) {
        if (profileId == null) {
            return Optional.empty();
        }
        List<CacheMeta> rows = jdbcTemplate.query(
                SELECT_LATEST_META,
                (resultSet, rowNum) -> {
                    OffsetDateTime generatedAt = resultSet.getObject("generated_at", OffsetDateTime.class);
                    OffsetDateTime expiresAt = resultSet.getObject("expires_at", OffsetDateTime.class);
                    long validCount = resultSet.getLong("valid_count");
                    if (generatedAt == null && expiresAt == null && validCount == 0) {
                        return null;
                    }
                    return new CacheMeta(generatedAt, expiresAt, validCount);
                },
                now,
                profileId);
        return rows.stream().filter(java.util.Objects::nonNull).findFirst();
    }

    private List<String> readSkills(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(rawJson, new TypeReference<List<String>>() {
            });
        } catch (Exception exception) {
            return List.of();
        }
    }

    private String writeSkills(List<String> skills) {
        try {
            return objectMapper.writeValueAsString(skills == null ? List.of() : skills);
        } catch (Exception exception) {
            throw new IllegalStateException("Không ghi được kỹ năng gợi ý vào cache.", exception);
        }
    }

    public record CachedRecommendation(
            Long jobId,
            BigDecimal score,
            List<String> matchedSkills,
            List<String> missingSkills
    ) {
    }

    public record CacheMeta(
            OffsetDateTime generatedAt,
            OffsetDateTime expiresAt,
            long validCount
    ) {
    }
}
