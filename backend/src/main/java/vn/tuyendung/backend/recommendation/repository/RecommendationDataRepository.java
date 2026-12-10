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
 * Dữ liệu cần cho chấm điểm lai (M15/FR-22): hồ sơ, kỹ năng, kinh nghiệm của ứng viên
 * và thông tin/kỹ năng của các tin trong Top-30 (M14).
 */
@Repository
public class RecommendationDataRepository {

    private static final String SELECT_PROFILE = """
            SELECT location, desired_salary_min, work_type
            FROM ho_so_ung_vien
            WHERE profile_id = ?
            """;

    private static final String SELECT_SKILLS = """
            SELECT category_id, skill_name
            FROM ky_nang_ung_vien
            WHERE profile_id = ?
            ORDER BY skill_name
            """;

    private static final String SELECT_EXPERIENCES = """
            SELECT start_date, end_date
            FROM kinh_nghiem
            WHERE profile_id = ?
            ORDER BY start_date
            """;

    private final JdbcTemplate jdbcTemplate;

    public RecommendationDataRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<ProfileData> findProfile(Long profileId) {
        List<ProfileData> rows = jdbcTemplate.query(
                SELECT_PROFILE,
                (resultSet, rowNum) -> new ProfileData(
                        resultSet.getString("location"),
                        toLong(resultSet.getBigDecimal("desired_salary_min")),
                        resultSet.getString("work_type")),
                profileId);
        return rows.stream().findFirst();
    }

    public List<CandidateSkillData> findSkills(Long profileId) {
        return jdbcTemplate.query(
                SELECT_SKILLS,
                (resultSet, rowNum) -> new CandidateSkillData(
                        toLong(resultSet.getBigDecimal("category_id")),
                        resultSet.getString("skill_name")),
                profileId);
    }

    public List<ExperienceData> findExperiences(Long profileId) {
        return jdbcTemplate.query(
                SELECT_EXPERIENCES,
                (resultSet, rowNum) -> new ExperienceData(
                        toLocalDate(resultSet, "start_date"),
                        toLocalDate(resultSet, "end_date")),
                profileId);
    }

    public List<JobData> findJobs(List<Long> jobIds) {
        if (jobIds == null || jobIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(jobIds.size(), "?"));
        String sql = """
                SELECT job_id, min_experience, job_level, location, salary_max, work_type
                FROM tin_tuyen_dung
                WHERE job_id IN (%s)
                """.formatted(placeholders);
        return jdbcTemplate.query(
                sql,
                (resultSet, rowNum) -> new JobData(
                        resultSet.getLong("job_id"),
                        resultSet.getBigDecimal("min_experience"),
                        resultSet.getString("job_level"),
                        resultSet.getString("location"),
                        resultSet.getBigDecimal("salary_max"),
                        resultSet.getString("work_type")),
                jobIds.toArray());
    }

    public List<JobSkillData> findJobSkills(List<Long> jobIds) {
        if (jobIds == null || jobIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(jobIds.size(), "?"));
        String sql = """
                SELECT tk.job_id, tk.category_id, dm.name, tk.weight
                FROM tin_ky_nang tk
                JOIN danh_muc dm ON dm.category_id = tk.category_id
                WHERE tk.job_id IN (%s)
                ORDER BY tk.job_id, dm.name
                """.formatted(placeholders);
        return jdbcTemplate.query(
                sql,
                (resultSet, rowNum) -> new JobSkillData(
                        resultSet.getLong("job_id"),
                        toLong(resultSet.getBigDecimal("category_id")),
                        resultSet.getString("name"),
                        toInteger(resultSet.getBigDecimal("weight"))),
                jobIds.toArray());
    }

    /** Tiêu đề/công ty/hạn nộp của các tin đã chấm điểm để dựng Top-10 (M16). */
    public List<JobSummaryData> findJobSummaries(List<Long> jobIds) {
        if (jobIds == null || jobIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(jobIds.size(), "?"));
        String sql = """
                SELECT t.job_id, t.title, c.name AS company, t.deadline
                FROM tin_tuyen_dung t
                JOIN ho_so_cong_ty c ON c.company_id = t.company_id
                WHERE t.job_id IN (%s)
                """.formatted(placeholders);
        return jdbcTemplate.query(
                sql,
                (resultSet, rowNum) -> new JobSummaryData(
                        resultSet.getLong("job_id"),
                        resultSet.getString("title"),
                        resultSet.getString("company"),
                        toLocalDate(resultSet, "deadline")),
                jobIds.toArray());
    }

    /** Tin mới duyệt/còn hạn cho nhánh dự phòng E1/E2 (M16). */
    public List<FallbackJobData> findLatestOpenJobs(int limit) {
        return findFallbackJobs("t.approved_at DESC NULLS LAST, t.job_id DESC", limit);
    }

    /** Tin nhiều lượt xem/còn hạn cho nhánh dự phòng E1 (M16). */
    public List<FallbackJobData> findMostViewedOpenJobs(int limit) {
        return findFallbackJobs("t.view_count DESC, t.job_id DESC", limit);
    }

    private List<FallbackJobData> findFallbackJobs(String orderBy, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        String sql = """
                SELECT t.job_id, t.title, c.name AS company, t.location,
                       t.salary_min, t.salary_max, t.deadline
                FROM tin_tuyen_dung t
                JOIN ho_so_cong_ty c ON c.company_id = t.company_id
                WHERE t.status = 'APPROVED'
                  AND t.deadline IS NOT NULL
                  AND t.deadline >= CURRENT_DATE
                ORDER BY %s
                LIMIT ?
                """.formatted(orderBy);
        return jdbcTemplate.query(
                sql,
                (resultSet, rowNum) -> new FallbackJobData(
                        resultSet.getLong("job_id"),
                        resultSet.getString("title"),
                        resultSet.getString("company"),
                        resultSet.getString("location"),
                        resultSet.getBigDecimal("salary_min"),
                        resultSet.getBigDecimal("salary_max"),
                        toLocalDate(resultSet, "deadline")),
                limit);
    }

    private static Long toLong(BigDecimal value) {
        return value == null ? null : value.longValue();
    }

    private static Integer toInteger(BigDecimal value) {
        return value == null ? null : value.intValue();
    }

    private static LocalDate toLocalDate(ResultSet resultSet, String column) throws SQLException {
        Date value = resultSet.getDate(column);
        return value == null ? null : value.toLocalDate();
    }

    public record ProfileData(String location, Long desiredSalaryMin, String workType) {
    }

    public record CandidateSkillData(Long categoryId, String name) {
    }

    public record ExperienceData(LocalDate startDate, LocalDate endDate) {
    }

    public record JobData(
            Long jobId,
            BigDecimal minExperience,
            String jobLevel,
            String location,
            BigDecimal salaryMax,
            String workType
    ) {
    }

    public record JobSkillData(Long jobId, Long categoryId, String name, Integer weight) {
    }

    public record JobSummaryData(Long jobId, String title, String company, LocalDate deadline) {
    }

    public record FallbackJobData(
            Long jobId,
            String title,
            String company,
            String location,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            LocalDate deadline
    ) {
    }
}
