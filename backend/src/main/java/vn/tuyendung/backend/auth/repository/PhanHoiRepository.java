package vn.tuyendung.backend.auth.repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import vn.tuyendung.backend.auth.entity.HanhDongPhanHoi;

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

    /** Một hành động phản hồi gần nhất của ứng viên với một tin. */
    public record LatestAction(Long jobId, HanhDongPhanHoi action) {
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
