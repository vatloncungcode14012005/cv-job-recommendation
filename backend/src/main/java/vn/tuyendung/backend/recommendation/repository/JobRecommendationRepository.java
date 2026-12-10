package vn.tuyendung.backend.recommendation.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import vn.tuyendung.backend.recommendation.dto.JobCandidate;

/**
 * M14 — truy vấn pgvector Top-N tin gần vector hồ sơ nhất.
 * Bảng {@code embedding} dùng kiểu pgvector nên chỉ đọc bằng JDBC.
 */
@Repository
public class JobRecommendationRepository {

    /**
     * Lấy vector hồ sơ dạng literal pgvector; chỉ hồ sơ đã xác nhận (BR-03) mới có gợi ý.
     */
    private static final String SELECT_PROFILE_VECTOR = """
            SELECT e.vector::text
            FROM embedding e
            JOIN ho_so_ung_vien p ON p.profile_id = e.profile_id
            WHERE e.profile_id = ?
              AND p.deleted_at IS NULL
              AND p.profile_status = 'CONFIRMED'
            """;

    /**
     * Top-N tin gần nhất theo cosine distance. Lọc cứng: tin {@code APPROVED}, còn hạn nộp,
     * ứng viên chưa có đơn ứng tuyển còn hiệu lực (mọi trạng thái trừ {@code WITHDRAWN},
     * khớp partial unique index {@code uq_ho_so_ung_tuyen_active}).
     * Điều kiện {@code e.job_id IS NOT NULL} khớp partial HNSW index trên {@code embedding}.
     */
    private static final String SELECT_TOP_JOB_CANDIDATES = """
            SELECT e.job_id,
                   1 - (e.vector <=> CAST(? AS vector)) AS similarity
            FROM embedding e
            JOIN tin_tuyen_dung t ON t.job_id = e.job_id
            WHERE e.job_id IS NOT NULL
              AND t.status = 'APPROVED'
              AND t.deadline IS NOT NULL
              AND t.deadline >= CURRENT_DATE
              AND NOT EXISTS (
                  SELECT 1
                  FROM ho_so_ung_tuyen a
                  WHERE a.job_id = t.job_id
                    AND a.profile_id = ?
                    AND a.status <> 'WITHDRAWN'
              )
            ORDER BY e.vector <=> CAST(? AS vector)
            LIMIT ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public JobRecommendationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<String> findProfileVectorLiteral(Long profileId) {
        List<String> literals = jdbcTemplate.query(
                SELECT_PROFILE_VECTOR,
                (resultSet, rowNum) -> resultSet.getString(1),
                profileId);
        return literals.stream().findFirst();
    }

    public List<JobCandidate> findTopJobCandidates(String profileVectorLiteral, Long profileId, int limit) {
        return jdbcTemplate.query(
                SELECT_TOP_JOB_CANDIDATES,
                (resultSet, rowNum) -> new JobCandidate(
                        resultSet.getLong("job_id"),
                        resultSet.getDouble("similarity")),
                profileVectorLiteral,
                profileId,
                profileVectorLiteral,
                limit);
    }
}
