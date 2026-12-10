package vn.tuyendung.backend.job.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import vn.tuyendung.backend.common.entity.HinhThucLamViec;

/**
 * M12/M13 (QT-05/FR-16) — đọc tin tuyển dụng công khai. Chỉ trả tin {@code APPROVED} còn hạn nộp;
 * dựng điều kiện lọc động bằng JDBC để tham số tuỳ chọn không phải khai báo kiểu NULL trong JPQL.
 */
@Repository
public class PublicJobRepository {

    private static final String SELECT_PAGE = """
            SELECT t.job_id, t.title, c.name AS company_name, c.logo_url, t.location, t.work_type,
                   t.salary_min, t.salary_max, t.deadline, t.industry_id,
                   dm.name AS industry_name, t.approved_at
            FROM tin_tuyen_dung t
            JOIN ho_so_cong_ty c ON c.company_id = t.company_id
            LEFT JOIN danh_muc dm ON dm.category_id = t.industry_id
            """;

    private static final String SELECT_DETAIL = """
            SELECT t.job_id, t.title, t.description, t.required_skills, t.min_experience, t.job_level,
                   t.location, t.salary_min, t.salary_max, t.work_type, t.deadline, t.industry_id,
                   t.approved_at, t.created_at,
                   c.company_id, c.name AS company_name, c.website, c.address,
                   c.description AS company_description, c.logo_url, c.company_size,
                   dm.name AS industry_name
            FROM tin_tuyen_dung t
            JOIN ho_so_cong_ty c ON c.company_id = t.company_id
            LEFT JOIN danh_muc dm ON dm.category_id = t.industry_id
            WHERE t.job_id = ?
              AND t.status = 'APPROVED'
              AND t.deadline IS NOT NULL
              AND t.deadline >= CURRENT_DATE
            """;

    private static final RowMapper<PublicJobRow> ROW_MAPPER = (resultSet, rowNum) -> new PublicJobRow(
            resultSet.getLong("job_id"),
            resultSet.getString("title"),
            resultSet.getString("company_name"),
            resultSet.getString("logo_url"),
            resultSet.getString("location"),
            resultSet.getString("work_type"),
            resultSet.getBigDecimal("salary_min"),
            resultSet.getBigDecimal("salary_max"),
            toLocalDate(resultSet, "deadline"),
            toLong(resultSet.getBigDecimal("industry_id")),
            resultSet.getString("industry_name"),
            resultSet.getObject("approved_at", OffsetDateTime.class)
    );

    private static final RowMapper<PublicJobDetailRow> DETAIL_MAPPER = (resultSet, rowNum) -> new PublicJobDetailRow(
            resultSet.getLong("job_id"),
            resultSet.getString("title"),
            resultSet.getString("description"),
            resultSet.getString("required_skills"),
            resultSet.getBigDecimal("min_experience"),
            resultSet.getString("job_level"),
            resultSet.getString("location"),
            resultSet.getBigDecimal("salary_min"),
            resultSet.getBigDecimal("salary_max"),
            resultSet.getString("work_type"),
            toLocalDate(resultSet, "deadline"),
            toLong(resultSet.getBigDecimal("industry_id")),
            resultSet.getString("industry_name"),
            resultSet.getLong("company_id"),
            resultSet.getString("company_name"),
            resultSet.getString("website"),
            resultSet.getString("address"),
            resultSet.getString("company_description"),
            resultSet.getString("logo_url"),
            resultSet.getString("company_size"),
            resultSet.getObject("approved_at", OffsetDateTime.class),
            resultSet.getObject("created_at", OffsetDateTime.class)
    );

    private final JdbcTemplate jdbcTemplate;

    public PublicJobRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long count(SearchFilter filter) {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT COUNT(*) FROM tin_tuyen_dung t JOIN ho_so_cong_ty c ON c.company_id = t.company_id "
                + whereClause(filter, params);
        Long total = jdbcTemplate.queryForObject(sql, Long.class, params.toArray());
        return total == null ? 0L : total;
    }

    public List<PublicJobRow> findPage(SearchFilter filter, long offset, int limit) {
        List<Object> params = new ArrayList<>();
        String sql = SELECT_PAGE
                + whereClause(filter, params)
                + " ORDER BY t.approved_at DESC NULLS LAST, t.job_id DESC LIMIT ? OFFSET ?";
        params.add(limit);
        params.add(offset);
        return jdbcTemplate.query(sql, ROW_MAPPER, params.toArray());
    }

    public Optional<PublicJobDetailRow> findPublicJob(Long jobId) {
        List<PublicJobDetailRow> rows = jdbcTemplate.query(SELECT_DETAIL, DETAIL_MAPPER, jobId);
        return rows.stream().findFirst();
    }

    /** Tăng lượt xem khi xem chi tiết tin công khai để nhánh fallback mostViewedJobs có dữ liệu thật. */
    public int incrementViewCount(Long jobId) {
        if (jobId == null) {
            return 0;
        }
        return jdbcTemplate.update(
                """
                UPDATE tin_tuyen_dung
                   SET view_count = view_count + 1
                 WHERE job_id = ?
                   AND status = 'APPROVED'
                   AND deadline IS NOT NULL
                   AND deadline >= CURRENT_DATE
                """,
                jobId);
    }

    /**
     * M13 — việc làm tương tự: cùng ngành nghề, đã duyệt, còn hạn và khác tin đang xem.
     * Tin mới duyệt lên trước.
     */
    public List<PublicJobRow> findSimilarJobs(Long jobId, Long industryId, int limit) {
        if (industryId == null || limit <= 0) {
            return List.of();
        }
        String sql = SELECT_PAGE + """
                 WHERE t.status = 'APPROVED'
                   AND t.deadline IS NOT NULL
                   AND t.deadline >= CURRENT_DATE
                   AND t.industry_id = ?
                   AND t.job_id <> ?
                 ORDER BY t.approved_at DESC NULLS LAST, t.job_id DESC
                 LIMIT ?
                """;
        return jdbcTemplate.query(sql, ROW_MAPPER, industryId, jobId, limit);
    }

    /**
     * FR-21 — việc làm tương tự theo vector pgvector HNSW Cosine {@code <=>} giữa embedding
     * của tin đang xem và các tin APPROVED còn hạn khác.
     */
    public List<PublicJobRow> findSimilarJobsByVector(Long jobId, int limit) {
        if (jobId == null || limit <= 0) {
            return List.of();
        }
        String sql = """
                WITH target AS (
                    SELECT vector
                    FROM embedding
                    WHERE job_id = ?
                )
                SELECT t.job_id, t.title, c.name AS company_name, c.logo_url, t.location, t.work_type,
                       t.salary_min, t.salary_max, t.deadline, t.industry_id,
                       dm.name AS industry_name, t.approved_at
                FROM embedding e
                CROSS JOIN target
                JOIN tin_tuyen_dung t ON t.job_id = e.job_id
                JOIN ho_so_cong_ty c ON c.company_id = t.company_id
                LEFT JOIN danh_muc dm ON dm.category_id = t.industry_id
                WHERE e.job_id IS NOT NULL
                  AND e.job_id <> ?
                  AND t.status = 'APPROVED'
                  AND t.deadline IS NOT NULL
                  AND t.deadline >= CURRENT_DATE
                ORDER BY e.vector <=> target.vector
                LIMIT ?
                """;
        return jdbcTemplate.query(sql, ROW_MAPPER, jobId, jobId, limit);
    }

    /**
     * Điều kiện chung: tin đã duyệt và còn hạn nộp. Từ khoá so khớp không phân biệt hoa/thường
     * trên chức danh, mô tả và tên công ty ({@code strpos} để ký tự {@code %} của người dùng
     * không bị hiểu là wildcard). Tin có {@code salary_max} trống ("thoả thuận") vẫn khớp lọc lương.
     */
    private String whereClause(SearchFilter filter, List<Object> params) {
        StringBuilder sql = new StringBuilder(
                " WHERE t.status = 'APPROVED' AND t.deadline IS NOT NULL AND t.deadline >= CURRENT_DATE");

        if (filter.keyword() != null) {
            sql.append(" AND (strpos(lower(t.title), lower(?)) > 0")
                    .append(" OR strpos(lower(t.description), lower(?)) > 0")
                    .append(" OR strpos(lower(c.name), lower(?)) > 0)");
            params.add(filter.keyword());
            params.add(filter.keyword());
            params.add(filter.keyword());
        }
        if (filter.industryId() != null) {
            sql.append(" AND t.industry_id = ?");
            params.add(filter.industryId());
        }
        if (filter.location() != null) {
            sql.append(" AND strpos(lower(t.location), lower(?)) > 0");
            params.add(filter.location());
        }
        if (filter.salaryMin() != null) {
            sql.append(" AND (t.salary_max IS NULL OR t.salary_max >= ?)");
            params.add(filter.salaryMin());
        }
        if (filter.workType() != null) {
            sql.append(" AND t.work_type = CAST(? AS hinh_thuc_lam_viec)");
            params.add(filter.workType().name());
        }
        return sql.toString();
    }

    private static LocalDate toLocalDate(ResultSet resultSet, String column) throws SQLException {
        java.sql.Date value = resultSet.getDate(column);
        return value == null ? null : value.toLocalDate();
    }

    private static Long toLong(BigDecimal value) {
        return value == null ? null : value.longValue();
    }

    /** Bộ lọc đã chuẩn hoá của QT-05; trường {@code null} nghĩa là không lọc theo tiêu chí đó. */
    public record SearchFilter(
            String keyword,
            Long industryId,
            String location,
            BigDecimal salaryMin,
            HinhThucLamViec workType
    ) {

        public SearchFilter {
            keyword = keyword == null || keyword.isBlank() ? null : keyword.strip();
            location = location == null || location.isBlank() ? null : location.strip();
        }
    }

    /** Một tin trong danh sách công khai. */
    public record PublicJobRow(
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
            OffsetDateTime approvedAt
    ) {
    }

    /** Chi tiết tin công khai kèm hồ sơ công ty. */
    public record PublicJobDetailRow(
            Long jobId,
            String title,
            String description,
            String requiredSkills,
            BigDecimal minExperience,
            String jobLevel,
            String location,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            String workType,
            LocalDate deadline,
            Long industryId,
            String industryName,
            Long companyId,
            String companyName,
            String website,
            String address,
            String companyDescription,
            String companyLogoUrl,
            String companySize,
            OffsetDateTime approvedAt,
            OffsetDateTime createdAt
    ) {
    }
}
