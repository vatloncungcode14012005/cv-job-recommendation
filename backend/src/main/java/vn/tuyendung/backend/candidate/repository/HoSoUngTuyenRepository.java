package vn.tuyendung.backend.candidate.repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;

/**
 * Truy vấn trên bảng {@code ho_so_ung_tuyen}: danh sách và rút hồ sơ của ứng viên (M20), đếm
 * hồ sơ theo tin (M24), ghi hồ sơ ứng tuyển kèm snapshot điểm/kỹ năng (M18/FR-17),
 * danh sách/chi tiết hồ sơ cho nhà tuyển dụng (M28–M29) và cập nhật trạng thái kèm ghi chú
 * theo ma trận Bảng 5.20 (M30).
 */
@Repository
public class HoSoUngTuyenRepository {

    private static final String SELECT_BY_PROFILE = """
            SELECT a.application_id, a.job_id, t.title, c.name AS company, t.location,
                   a.status, a.applied_at, a.match_score
            FROM ho_so_ung_tuyen a
            JOIN tin_tuyen_dung t ON t.job_id = a.job_id
            JOIN ho_so_cong_ty c ON c.company_id = t.company_id
            WHERE a.profile_id = ?
            ORDER BY a.applied_at DESC, a.application_id DESC
            """;

    private static final String SELECT_STATUS = """
            SELECT status
            FROM ho_so_ung_tuyen
            WHERE application_id = ? AND profile_id = ?
            """;

    private static final String WITHDRAW = """
            UPDATE ho_so_ung_tuyen
               SET status = 'WITHDRAWN', updated_at = ?
             WHERE application_id = ? AND profile_id = ?
               AND status IN ('SUBMITTED', 'VIEWED', 'INTERVIEW')
            """;

    private static final String EXISTS_ACTIVE_APPLICATION = """
            SELECT EXISTS (
                SELECT 1
                FROM ho_so_ung_tuyen
                WHERE job_id = ? AND profile_id = ? AND status <> 'WITHDRAWN'
            )
            """;

    private static final String SELECT_BY_JOB_FOR_EMPLOYER = """
            SELECT a.application_id, a.profile_id, p.full_name, p.desired_position,
                   a.status, a.applied_at, a.match_score
            FROM ho_so_ung_tuyen a
            JOIN ho_so_ung_vien p ON p.profile_id = a.profile_id
            WHERE a.job_id = ? AND a.status <> 'WITHDRAWN'
            ORDER BY a.match_score DESC NULLS LAST, a.applied_at DESC, a.application_id DESC
            LIMIT ? OFFSET ?
            """;

    private static final String SELECT_DETAIL_FOR_EMPLOYER = """
            SELECT a.application_id, a.job_id, a.profile_id, a.cover_letter, a.note,
                   a.status, a.applied_at, a.match_score, a.matched_skills, a.missing_skills,
                   p.full_name, p.phone, p.location, p.desired_position,
                   CAST(p.desired_salary_min AS BIGINT) AS desired_salary_min,
                   CAST(p.desired_salary_max AS BIGINT) AS desired_salary_max,
                   CAST(p.work_type AS text) AS work_type,
                   t.email,
                   c.cv_id, c.file_name, c.file_path, CAST(c.file_type AS text) AS file_type,
                   c.file_size_kb, c.uploaded_at, c.file_purged_at,
                   CAST(c.extraction_status AS text) AS extraction_status
            FROM ho_so_ung_tuyen a
            JOIN ho_so_ung_vien p ON p.profile_id = a.profile_id
            JOIN tai_khoan t ON t.account_id = p.account_id
            LEFT JOIN cv c ON c.cv_id = a.cv_id
            WHERE a.application_id = ? AND a.job_id = ?
            """;

    private static final String MARK_VIEWED = """
            UPDATE ho_so_ung_tuyen
               SET status = 'VIEWED', updated_at = ?
             WHERE application_id = ? AND status = 'SUBMITTED'
            """;

    private static final String SELECT_STATUS_FOR_EMPLOYER = """
            SELECT status
            FROM ho_so_ung_tuyen
            WHERE application_id = ? AND job_id = ?
            """;

    private static final String UPDATE_STATUS = """
            UPDATE ho_so_ung_tuyen
               SET status = CAST(? AS trang_thai_ung_tuyen),
                   note = COALESCE(?, note),
                   updated_at = ?
             WHERE application_id = ? AND job_id = ?
               AND status = CAST(? AS trang_thai_ung_tuyen)
            RETURNING status, note, updated_at
            """;

    private static final String SELECT_NOTIFICATION_TARGET = """
            SELECT p.account_id, t.title, c.name AS company
            FROM ho_so_ung_tuyen a
            JOIN ho_so_ung_vien p ON p.profile_id = a.profile_id
            JOIN tin_tuyen_dung t ON t.job_id = a.job_id
            JOIN ho_so_cong_ty c ON c.company_id = t.company_id
            WHERE a.application_id = ?
            """;

    private static final String SELECT_EMPLOYER_NOTIFICATION_TARGET = """
            SELECT c.account_id, t.title, p.full_name
            FROM ho_so_ung_tuyen a
            JOIN ho_so_ung_vien p ON p.profile_id = a.profile_id
            JOIN tin_tuyen_dung t ON t.job_id = a.job_id
            JOIN ho_so_cong_ty c ON c.company_id = t.company_id
            WHERE a.application_id = ?
            """;

    private static final String EXISTS_FOR_EMPLOYER_AND_CV = """
            SELECT EXISTS (
                SELECT 1
                FROM ho_so_ung_tuyen a
                JOIN tin_tuyen_dung t ON t.job_id = a.job_id
                WHERE t.company_id = ?
                  AND a.cv_id = ?
                  AND a.status <> 'WITHDRAWN'
            )
            """;

    private static final String EXISTS_FOR_EMPLOYER_AND_PROFILE = """
            SELECT EXISTS (
                SELECT 1
                FROM ho_so_ung_tuyen a
                JOIN tin_tuyen_dung t ON t.job_id = a.job_id
                WHERE t.company_id = ?
                  AND a.profile_id = ?
                  AND a.status <> 'WITHDRAWN'
            )
            """;

    private static final String COUNT_BY_JOB = """
            SELECT COUNT(*)
            FROM ho_so_ung_tuyen
            WHERE job_id = ? AND status <> 'WITHDRAWN'
            """;

    private static final String INSERT_APPLICATION = """
            INSERT INTO ho_so_ung_tuyen
                (job_id, profile_id, cv_id, cover_letter, status, applied_at,
                 match_score, matched_skills, missing_skills, created_at, updated_at)
            VALUES (?, ?, ?, ?, CAST(? AS trang_thai_ung_tuyen), ?,
                    ?, CAST(? AS jsonb), CAST(? AS jsonb), ?, ?)
            RETURNING application_id
            """;

    private static final String COUNT_BY_STATUS = """
            SELECT status, COUNT(*) AS so_luong
            FROM ho_so_ung_tuyen
            GROUP BY status
            """;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public HoSoUngTuyenRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Đếm số hồ sơ của từng tin trong một câu query (tránh N+1), bỏ hồ sơ ứng viên đã rút
     * ({@code WITHDRAWN}) vì không còn chờ nhà tuyển dụng xử lý (QT-10).
     */
    public Map<Long, Long> demHoSoTheoJobIds(List<Long> jobIds) {
        if (jobIds == null || jobIds.isEmpty()) {
            return Map.of();
        }
        String placeholders = jobIds.stream().map(id -> "?").collect(Collectors.joining(", "));
        Map<Long, Long> counts = new LinkedHashMap<>();
        jdbcTemplate.query(
                "SELECT job_id, COUNT(*) FROM ho_so_ung_tuyen"
                        + " WHERE job_id IN (" + placeholders + ") AND status <> 'WITHDRAWN'"
                        + " GROUP BY job_id",
                resultSet -> {
                    counts.put(resultSet.getLong(1), resultSet.getLong(2));
                },
                jobIds.toArray()
        );
        return counts;
    }

    public List<ApplicationListItem> findByProfileId(Long profileId) {
        return jdbcTemplate.query(
                SELECT_BY_PROFILE,
                (resultSet, rowNum) -> new ApplicationListItem(
                        resultSet.getLong("application_id"),
                        resultSet.getLong("job_id"),
                        resultSet.getString("title"),
                        resultSet.getString("company"),
                        resultSet.getString("location"),
                        TrangThaiUngTuyen.valueOf(resultSet.getString("status")),
                        resultSet.getObject("applied_at", OffsetDateTime.class),
                        resultSet.getBigDecimal("match_score")),
                profileId);
    }

    /** M28 — một trang hồ sơ ứng tuyển của tin, đã sắp theo điểm snapshot giảm dần. */
    public List<EmployerApplicationRow> findForEmployer(Long jobId, int limit, long offset) {
        return jdbcTemplate.query(
                SELECT_BY_JOB_FOR_EMPLOYER,
                (resultSet, rowNum) -> new EmployerApplicationRow(
                        resultSet.getLong("application_id"),
                        resultSet.getLong("profile_id"),
                        resultSet.getString("full_name"),
                        resultSet.getString("desired_position"),
                        TrangThaiUngTuyen.valueOf(resultSet.getString("status")),
                        resultSet.getObject("applied_at", OffsetDateTime.class),
                        resultSet.getBigDecimal("match_score")),
                jobId,
                limit,
                offset);
    }

    /** M29 — chi tiết một hồ sơ ứng tuyển kèm thông tin ứng viên và CV đã nộp. */
    public Optional<EmployerApplicationDetailRow> findDetailForEmployer(Long applicationId, Long jobId) {
        List<EmployerApplicationDetailRow> rows = jdbcTemplate.query(
                SELECT_DETAIL_FOR_EMPLOYER,
                (resultSet, rowNum) -> new EmployerApplicationDetailRow(
                        resultSet.getLong("application_id"),
                        resultSet.getLong("job_id"),
                        resultSet.getLong("profile_id"),
                        resultSet.getString("cover_letter"),
                        resultSet.getString("note"),
                        TrangThaiUngTuyen.valueOf(resultSet.getString("status")),
                        resultSet.getObject("applied_at", OffsetDateTime.class),
                        resultSet.getBigDecimal("match_score"),
                        readSkills(resultSet.getString("matched_skills")),
                        readSkills(resultSet.getString("missing_skills")),
                        resultSet.getString("full_name"),
                        resultSet.getString("phone"),
                        resultSet.getString("location"),
                        resultSet.getString("desired_position"),
                        resultSet.getObject("desired_salary_min", Long.class),
                        resultSet.getObject("desired_salary_max", Long.class),
                        resultSet.getString("work_type"),
                        resultSet.getString("email"),
                        resultSet.getObject("cv_id", Long.class),
                        resultSet.getString("file_name"),
                        resultSet.getString("file_path"),
                        resultSet.getString("file_type"),
                        resultSet.getObject("file_size_kb", Integer.class),
                        resultSet.getObject("uploaded_at", OffsetDateTime.class),
                        resultSet.getObject("file_purged_at", OffsetDateTime.class),
                        resultSet.getString("extraction_status")),
                applicationId,
                jobId);
        return rows.stream().findFirst();
    }

    /** M29 — chuyển hồ sơ `SUBMITTED` sang `VIEWED`; trả 0 nếu hồ sơ đã được xem trước đó. */
    public int markViewed(Long applicationId, OffsetDateTime now) {
        return jdbcTemplate.update(MARK_VIEWED, now, applicationId);
    }

    /** M30 — trạng thái hiện tại của hồ sơ trong tin của nhà tuyển dụng. */
    public Optional<TrangThaiUngTuyen> findStatusForEmployer(Long applicationId, Long jobId) {
        List<TrangThaiUngTuyen> statuses = jdbcTemplate.query(
                SELECT_STATUS_FOR_EMPLOYER,
                (resultSet, rowNum) -> TrangThaiUngTuyen.valueOf(resultSet.getString("status")),
                applicationId,
                jobId);
        return statuses.stream().findFirst();
    }

    /**
     * M30 — chuyển hồ sơ từ `from` sang `to`, ghi đè ghi chú khi `note` khác null.
     * Trả rỗng khi hồ sơ không còn ở trạng thái `from` (request khác vừa đổi trước).
     */
    public Optional<StatusUpdateRow> updateStatus(Long applicationId,
                                                  Long jobId,
                                                  TrangThaiUngTuyen from,
                                                  TrangThaiUngTuyen to,
                                                  String note,
                                                  OffsetDateTime now) {
        List<StatusUpdateRow> rows = jdbcTemplate.query(
                UPDATE_STATUS,
                (resultSet, rowNum) -> new StatusUpdateRow(
                        TrangThaiUngTuyen.valueOf(resultSet.getString("status")),
                        resultSet.getString("note"),
                        resultSet.getObject("updated_at", OffsetDateTime.class)),
                to.name(),
                note,
                now,
                applicationId,
                jobId,
                from.name());
        return rows.stream().findFirst();
    }

    /** M31 — tài khoản ứng viên nhận thông báo kèm chức danh tin và tên công ty. */
    public Optional<NotificationTarget> findNotificationTarget(Long applicationId) {
        List<NotificationTarget> rows = jdbcTemplate.query(
                SELECT_NOTIFICATION_TARGET,
                (resultSet, rowNum) -> new NotificationTarget(
                        resultSet.getLong("account_id"),
                        resultSet.getString("title"),
                        resultSet.getString("company")),
                applicationId);
        return rows.stream().findFirst();
    }

    /** Tài khoản nhà tuyển dụng nhận thông báo khi ứng viên rút hồ sơ. */
    public Optional<EmployerNotificationTarget> findEmployerNotificationTarget(Long applicationId) {
        List<EmployerNotificationTarget> rows = jdbcTemplate.query(
                SELECT_EMPLOYER_NOTIFICATION_TARGET,
                (resultSet, rowNum) -> new EmployerNotificationTarget(
                        resultSet.getLong("account_id"),
                        resultSet.getString("title"),
                        resultSet.getString("full_name")),
                applicationId);
        return rows.stream().findFirst();
    }

    /** Kiểm tra CV đã được dùng ứng tuyển vào tin của công ty hay chưa (BR-05). */
    public boolean existsForEmployerAndCv(Long companyId, Long cvId) {
        if (companyId == null || cvId == null) {
            return false;
        }
        Boolean exists = jdbcTemplate.queryForObject(
                EXISTS_FOR_EMPLOYER_AND_CV, Boolean.class, companyId, cvId);
        return Boolean.TRUE.equals(exists);
    }

    /** Kiểm tra ứng viên đã ứng tuyển vào tin của công ty hay chưa (BR-05). */
    public boolean existsForEmployerAndProfile(Long companyId, Long profileId) {
        if (companyId == null || profileId == null) {
            return false;
        }
        Boolean exists = jdbcTemplate.queryForObject(
                EXISTS_FOR_EMPLOYER_AND_PROFILE, Boolean.class, companyId, profileId);
        return Boolean.TRUE.equals(exists);
    }

    /** M28 — tổng số hồ sơ còn hiệu lực của tin (bỏ hồ sơ đã rút) để tính số trang. */
    public long countForEmployer(Long jobId) {
        Long count = jdbcTemplate.queryForObject(COUNT_BY_JOB, Long.class, jobId);
        return count == null ? 0L : count;
    }

    public Optional<TrangThaiUngTuyen> findStatus(Long applicationId, Long profileId) {
        List<TrangThaiUngTuyen> statuses = jdbcTemplate.query(
                SELECT_STATUS,
                (resultSet, rowNum) -> TrangThaiUngTuyen.valueOf(resultSet.getString("status")),
                applicationId,
                profileId);
        return statuses.stream().findFirst();
    }

    public int withdraw(Long applicationId, Long profileId, OffsetDateTime now) {
        return jdbcTemplate.update(WITHDRAW, now, applicationId, profileId);
    }

    public boolean existsActiveApplication(Long jobId, Long profileId) {
        Boolean exists = jdbcTemplate.queryForObject(
                EXISTS_ACTIVE_APPLICATION, Boolean.class, jobId, profileId);
        return Boolean.TRUE.equals(exists);
    }

    /**
     * Ghi hồ sơ ứng tuyển trạng thái {@code SUBMITTED} và trả {@code application_id} vừa tạo.
     * Snapshot điểm/kỹ năng là dữ liệu tại thời điểm nộp: điểm gợi ý có thể đổi về sau nhưng
     * hồ sơ đã nộp giữ nguyên (QT-07 bước 3).
     */
    public Long insertApplication(Long jobId,
                                  Long profileId,
                                  Long cvId,
                                  String coverLetter,
                                  BigDecimal matchScore,
                                  List<String> matchedSkills,
                                  List<String> missingSkills,
                                  OffsetDateTime now) {
        return jdbcTemplate.queryForObject(
                INSERT_APPLICATION,
                Long.class,
                jobId,
                profileId,
                cvId,
                coverLetter,
                "SUBMITTED",
                now,
                matchScore,
                matchedSkills == null ? null : writeSkills(matchedSkills),
                missingSkills == null ? null : writeSkills(missingSkills),
                now,
                now);
    }

    /** Đọc cột JSONB kỹ năng; dữ liệu hỏng/không phải mảng chuỗi được coi như không có. */
    private List<String> readSkills(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception exception) {
            return List.of();
        }
    }

    private String writeSkills(List<String> skills) {
        try {
            return objectMapper.writeValueAsString(skills);
        } catch (Exception exception) {
            throw new IllegalStateException("Không ghi được kỹ năng của hồ sơ ứng tuyển.", exception);
        }
    }

    /** M40 — đếm tổng hồ sơ ứng tuyển theo từng trạng thái. */
    public Map<TrangThaiUngTuyen, Long> demHoSoTheoTrangThai() {
        return jdbcTemplate.query(COUNT_BY_STATUS, (ResultSetExtractor<Map<TrangThaiUngTuyen, Long>>) resultSet -> {
            Map<TrangThaiUngTuyen, Long> counts = new LinkedHashMap<>();
            while (resultSet.next()) {
                TrangThaiUngTuyen status = TrangThaiUngTuyen.valueOf(resultSet.getString("status"));
                counts.put(status, resultSet.getLong("so_luong"));
            }
            return counts;
        });
    }

    public record EmployerApplicationDetailRow(
            Long applicationId,
            Long jobId,
            Long profileId,
            String coverLetter,
            String note,
            TrangThaiUngTuyen status,
            OffsetDateTime appliedAt,
            BigDecimal matchScore,
            List<String> matchedSkills,
            List<String> missingSkills,
            String fullName,
            String phone,
            String location,
            String desiredPosition,
            Long desiredSalaryMin,
            Long desiredSalaryMax,
            String workType,
            String email,
            Long cvId,
            String cvFileName,
            String cvFilePath,
            String cvFileType,
            Integer cvFileSizeKb,
            OffsetDateTime cvUploadedAt,
            OffsetDateTime cvFilePurgedAt,
            String cvExtractionStatus
    ) {
    }

    public record NotificationTarget(
            Long accountId,
            String jobTitle,
            String companyName
    ) {
    }

    public record EmployerNotificationTarget(
            Long accountId,
            String jobTitle,
            String candidateName
    ) {
    }

    public record StatusUpdateRow(
            TrangThaiUngTuyen status,
            String note,
            OffsetDateTime updatedAt
    ) {
    }

    public record EmployerApplicationRow(
            Long applicationId,
            Long profileId,
            String fullName,
            String desiredPosition,
            TrangThaiUngTuyen status,
            OffsetDateTime appliedAt,
            BigDecimal matchScore
    ) {
    }

    public record ApplicationListItem(
            Long applicationId,
            Long jobId,
            String jobTitle,
            String company,
            String location,
            TrangThaiUngTuyen status,
            OffsetDateTime appliedAt,
            BigDecimal matchScore
    ) {
    }
}
