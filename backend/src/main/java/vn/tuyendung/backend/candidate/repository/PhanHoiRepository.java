package vn.tuyendung.backend.candidate.repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;

/**
 * M34/FR-25 — ghi sự kiện phản hồi của ứng viên vào {@code phan_hoi}. Bảng là nhật ký chỉ
 * thêm (append-only): mỗi lần ứng viên xem/lưu/bỏ lưu/ứng tuyển/bỏ qua một tin là một dòng
 * mới, nên truy vấn M35/M36 chỉ lấy sự kiện gần nhất của mỗi tin.
 */
@Repository
public class PhanHoiRepository {

    private static final String INSERT_EVENT = """
            INSERT INTO phan_hoi (profile_id, job_id, action, created_at, updated_at)
            VALUES (?, ?, CAST(? AS hanh_dong_phan_hoi), ?, ?)
            RETURNING feedback_id
            """;

    /**
     * M35 — việc làm đang lưu: lấy sự kiện {@code SAVE}/{@code UNSAVE} gần nhất của mỗi tin
     * (VIEW/APPLY/SKIP không làm đổi trạng thái đã lưu), chỉ giữ tin có sự kiện gần nhất là
     * {@code SAVE}, sắp theo thời điểm lưu giảm dần. {@code is_open} cho biết tin còn nhận
     * hồ sơ (đã duyệt và chưa quá hạn) để giao diện gắn nhãn "đã đóng".
     */
    private static final String SELECT_SAVED_JOBS = """
            WITH latest AS (
                SELECT DISTINCT ON (job_id) job_id, action, created_at
                FROM phan_hoi
                WHERE profile_id = ?
                  AND action IN ('SAVE', 'UNSAVE')
                ORDER BY job_id, created_at DESC, feedback_id DESC
            )
            SELECT t.job_id, t.title, c.name AS company_name, c.logo_url, t.location,
                   t.work_type, t.salary_min, t.salary_max, t.deadline, t.industry_id,
                   dm.name AS industry_name, l.created_at AS saved_at,
                   (t.status = 'APPROVED' AND t.deadline IS NOT NULL
                        AND t.deadline >= CURRENT_DATE) AS is_open
            FROM latest l
            JOIN tin_tuyen_dung t ON t.job_id = l.job_id
            JOIN ho_so_cong_ty c ON c.company_id = t.company_id
            LEFT JOIN danh_muc dm ON dm.category_id = t.industry_id
            WHERE l.action = 'SAVE'
            ORDER BY l.created_at DESC, t.job_id DESC
            """;

    /**
     * Re-ranking theo hành vi (M34 → M16/M17) — sự kiện gần nhất của mỗi tin trong cửa sổ thời
     * gian, để điều chỉnh nhẹ điểm gợi ý. Mọi hành động đều được lấy (VIEW/SAVE/UNSAVE/APPLY/
     * SKIP); cùng thời điểm thì ưu tiên {@code feedback_id} lớn hơn (bản ghi mới nhất).
     */
    private static final String SELECT_LATEST_ACTIONS = """
            SELECT DISTINCT ON (job_id) job_id, action
            FROM phan_hoi
            WHERE profile_id = ?
              AND created_at >= ?
              AND job_id IN (%s)
            ORDER BY job_id, created_at DESC, feedback_id DESC
            """;

    /**
     * Tính độ tương đồng cosine cao nhất của từng tin ứng viên đang xét với các tin ứng viên đã
     * {@code SAVE} (chưa {@code UNSAVE}) hoặc {@code APPLY} trong cửa sổ thời gian (Phần 1–4 §1.1.6).
     */
    private static final String SELECT_SIMILARITY_TO_POSITIVE_JOBS = """
            WITH positive_jobs AS (
                SELECT job_id
                FROM (
                    SELECT DISTINCT ON (job_id) job_id, action
                    FROM phan_hoi
                    WHERE profile_id = ?
                      AND created_at >= ?
                      AND action IN ('SAVE', 'UNSAVE', 'APPLY')
                    ORDER BY job_id, created_at DESC, feedback_id DESC
                ) latest_intent
                WHERE action IN ('SAVE', 'APPLY')
            )
            SELECT c.job_id,
                   MAX(1 - (c.vector <=> p.vector)) AS max_similarity
            FROM embedding c
            JOIN positive_jobs pj ON pj.job_id <> c.job_id
            JOIN embedding p ON p.job_id = pj.job_id
            WHERE c.job_id IN (%s)
            GROUP BY c.job_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public PhanHoiRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Ghi một sự kiện phản hồi và trả {@code feedback_id} vừa tạo. */
    public Long insertEvent(Long profileId,
                            Long jobId,
                            HanhDongPhanHoi action,
                            OffsetDateTime now) {
        return jdbcTemplate.queryForObject(
                INSERT_EVENT,
                Long.class,
                profileId,
                jobId,
                action.name(),
                now,
                now);
    }

    /** M35 — danh sách tin ứng viên đang lưu, sắp theo thời điểm lưu giảm dần. */
    public List<SavedJobRow> findSavedJobs(Long profileId) {
        if (profileId == null) {
            return List.of();
        }
        return jdbcTemplate.query(
                SELECT_SAVED_JOBS,
                (resultSet, rowNum) -> new SavedJobRow(
                        resultSet.getLong("job_id"),
                        resultSet.getString("title"),
                        resultSet.getString("company_name"),
                        resultSet.getString("logo_url"),
                        resultSet.getString("location"),
                        resultSet.getString("work_type"),
                        resultSet.getBigDecimal("salary_min"),
                        resultSet.getBigDecimal("salary_max"),
                        toLocalDate(resultSet.getDate("deadline")),
                        resultSet.getObject("industry_id", Long.class),
                        resultSet.getString("industry_name"),
                        resultSet.getObject("saved_at", OffsetDateTime.class),
                        resultSet.getBoolean("is_open")),
                profileId);
    }

    private static LocalDate toLocalDate(Date value) {
        return value == null ? null : value.toLocalDate();
    }

    /**
     * Re-ranking theo hành vi — hành động gần nhất của mỗi tin trong các tin đang xét, kể từ
     * {@code since}. Trả map {@code job_id → action}; rỗng khi không có dữ liệu.
     */
    public Map<Long, HanhDongPhanHoi> findLatestActions(Long profileId,
                                                       List<Long> jobIds,
                                                       OffsetDateTime since) {
        if (profileId == null || jobIds == null || jobIds.isEmpty() || since == null) {
            return Map.of();
        }
        String placeholders = String.join(",", Collections.nCopies(jobIds.size(), "?"));
        String sql = SELECT_LATEST_ACTIONS.formatted(placeholders);

        List<Object> params = new java.util.ArrayList<>();
        params.add(profileId);
        params.add(since);
        params.addAll(jobIds);

        return jdbcTemplate.query(
                        sql,
                        (resultSet, rowNum) -> new LatestAction(
                                resultSet.getLong("job_id"),
                                HanhDongPhanHoi.valueOf(resultSet.getString("action"))),
                        params.toArray())
                .stream()
                .collect(Collectors.toMap(LatestAction::jobId, LatestAction::action, (left, right) -> left));
    }

    /**
     * Độ tương đồng cosine tối đa của mỗi tin trong {@code jobIds} với các tin đã SAVE/APPLY
     * gần đây của ứng viên. Trả map {@code job_id → max_similarity}; rỗng khi không có dữ liệu.
     */
    public Map<Long, Double> findMaxSimilarityToPositiveJobs(Long profileId,
                                                             List<Long> jobIds,
                                                             OffsetDateTime since) {
        if (profileId == null || jobIds == null || jobIds.isEmpty() || since == null) {
            return Map.of();
        }
        String placeholders = String.join(",", Collections.nCopies(jobIds.size(), "?"));
        String sql = SELECT_SIMILARITY_TO_POSITIVE_JOBS.formatted(placeholders);

        List<Object> params = new java.util.ArrayList<>();
        params.add(profileId);
        params.add(since);
        params.addAll(jobIds);

        return jdbcTemplate.query(
                        sql,
                        (resultSet, rowNum) -> {
                            Number similarity = (Number) resultSet.getObject("max_similarity");
                            return new JobSimilarity(
                                    resultSet.getLong("job_id"),
                                    similarity == null ? 0.0 : similarity.doubleValue());
                        },
                        params.toArray())
                .stream()
                .collect(Collectors.toMap(JobSimilarity::jobId, JobSimilarity::similarity, (left, right) -> left));
    }

    /** Một hành động phản hồi gần nhất của ứng viên với một tin. */
    public record LatestAction(Long jobId, HanhDongPhanHoi action) {
    }

    /** Độ tương đồng tối đa giữa một tin ứng viên và tập tin đã SAVE/APPLY. */
    public record JobSimilarity(Long jobId, double similarity) {
    }

    /** Tóm tắt phản hồi gần nhất theo từng tin của ứng viên trong cửa sổ thời gian. */
    public record BehaviorSummaryRow(
            long savedCount,
            long appliedCount,
            long skippedCount,
            long viewedCount
    ) {
        public static BehaviorSummaryRow empty() {
            return new BehaviorSummaryRow(0L, 0L, 0L, 0L);
        }
    }

    /** Đếm số lượng tin theo hành động gần nhất của ứng viên kể từ {@code since}. */
    public BehaviorSummaryRow countRecentBehaviorSummary(Long profileId, OffsetDateTime since) {
        if (profileId == null || since == null) {
            return BehaviorSummaryRow.empty();
        }
        String sql = """
                SELECT action::text AS action, COUNT(*) AS cnt
                FROM (
                    SELECT DISTINCT ON (job_id) job_id, action
                    FROM phan_hoi
                    WHERE profile_id = ?
                      AND created_at >= ?
                    ORDER BY job_id, created_at DESC, feedback_id DESC
                ) latest_actions
                GROUP BY action
                """;
        EnumMap<HanhDongPhanHoi, Long> counts = new EnumMap<>(HanhDongPhanHoi.class);
        jdbcTemplate.query(sql, (resultSet) -> {
            String actionStr = resultSet.getString("action");
            if (actionStr != null) {
                counts.put(HanhDongPhanHoi.valueOf(actionStr), resultSet.getLong("cnt"));
            }
        }, profileId, since);
        return new BehaviorSummaryRow(
                counts.getOrDefault(HanhDongPhanHoi.SAVE, 0L),
                counts.getOrDefault(HanhDongPhanHoi.APPLY, 0L),
                counts.getOrDefault(HanhDongPhanHoi.SKIP, 0L),
                counts.getOrDefault(HanhDongPhanHoi.VIEW, 0L));
    }

    /** Đếm toàn bộ sự kiện trong {@code phan_hoi} theo loại hành động (dành cho thống kê quản trị). */
    public Map<HanhDongPhanHoi, Long> countAllByAction() {
        String sql = "SELECT action::text AS action, COUNT(*) AS cnt FROM phan_hoi GROUP BY action";
        EnumMap<HanhDongPhanHoi, Long> counts = new EnumMap<>(HanhDongPhanHoi.class);
        jdbcTemplate.query(sql, (resultSet) -> {
            String actionStr = resultSet.getString("action");
            if (actionStr != null) {
                counts.put(HanhDongPhanHoi.valueOf(actionStr), resultSet.getLong("cnt"));
            }
        });
        return counts;
    }

    /** M35 — một tin đang lưu kèm công ty, ngành nghề và thời điểm lưu. */
    public record SavedJobRow(
            Long jobId,
            String title,
            String companyName,
            String companyLogoUrl,
            String location,
            String workType,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            LocalDate deadline,
            Long industryId,
            String industryName,
            OffsetDateTime savedAt,
            boolean open
    ) {
    }
}
