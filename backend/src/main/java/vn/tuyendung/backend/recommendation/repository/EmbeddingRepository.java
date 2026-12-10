package vn.tuyendung.backend.recommendation.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Bảng {@code embedding} dùng kiểu pgvector nên không map bằng JPA; chỉ ghi/kiểm tra bằng JDBC.
 */
@Repository
public class EmbeddingRepository {

    private static final String UPSERT_PROFILE_VECTOR = """
            INSERT INTO embedding (profile_id, model_name, dimension, vector, created_at, updated_at)
            VALUES (?, ?, ?, CAST(? AS vector), now(), now())
            ON CONFLICT (profile_id) DO UPDATE
            SET vector = EXCLUDED.vector,
                model_name = EXCLUDED.model_name,
                dimension = EXCLUDED.dimension,
                updated_at = now()
            """;

    private static final String UPSERT_JOB_VECTOR = """
            INSERT INTO embedding (job_id, model_name, dimension, vector, created_at, updated_at)
            VALUES (?, ?, ?, CAST(? AS vector), now(), now())
            ON CONFLICT (job_id) DO UPDATE
            SET vector = EXCLUDED.vector,
                model_name = EXCLUDED.model_name,
                dimension = EXCLUDED.dimension,
                updated_at = now()
            """;

    private final JdbcTemplate jdbcTemplate;

    public EmbeddingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void upsertProfileVector(Long profileId, String modelName, List<Double> vector) {
        String vectorLiteral = vector.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(",", "[", "]"));
        jdbcTemplate.update(UPSERT_PROFILE_VECTOR, profileId, modelName, vector.size(), vectorLiteral);
    }

    public void upsertJobVector(Long jobId, String modelName, List<Double> vector) {
        String vectorLiteral = vector.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(",", "[", "]"));
        jdbcTemplate.update(UPSERT_JOB_VECTOR, jobId, modelName, vector.size(), vectorLiteral);
    }

    public boolean existsByProfileId(Long profileId) {
        Boolean exists = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM embedding WHERE profile_id = ?)", Boolean.class, profileId);
        return Boolean.TRUE.equals(exists);
    }

    public boolean existsByJobId(Long jobId) {
        Boolean exists = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM embedding WHERE job_id = ?)", Boolean.class, jobId);
        return Boolean.TRUE.equals(exists);
    }

    public int deleteByProfileId(Long profileId) {
        if (profileId == null) {
            return 0;
        }
        return jdbcTemplate.update("DELETE FROM embedding WHERE profile_id = ?", profileId);
    }

    public java.util.Optional<Double> findCosineSimilarity(Long profileId, Long jobId) {
        if (profileId == null || jobId == null) {
            return java.util.Optional.empty();
        }
        List<Double> values = jdbcTemplate.query(
                """
                SELECT 1 - (ep.vector <=> ej.vector) AS similarity
                FROM embedding ep
                JOIN embedding ej ON ej.job_id = ?
                WHERE ep.profile_id = ?
                """,
                (resultSet, rowNum) -> {
                    Number value = (Number) resultSet.getObject("similarity");
                    return value == null ? null : value.doubleValue();
                },
                jobId,
                profileId);
        return values.stream().filter(java.util.Objects::nonNull).findFirst();
    }
}
