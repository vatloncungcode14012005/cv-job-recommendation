package vn.tuyendung.backend.notification.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import vn.tuyendung.backend.notification.entity.KenhThongBao;
import vn.tuyendung.backend.notification.entity.TrangThaiThongBao;

/**
 * M31 — ghi thông báo vào bảng {@code thong_bao} (FR-26): mỗi sự kiện sinh một dòng cho kênh
 * trong hệ thống và một dòng cho kênh email, kèm trạng thái gửi {@code QUEUED/SENT/FAILED}.
 * M36 — đọc danh sách kênh {@code IN_APP} của một tài khoản (lọc chưa đọc, phân trang, đếm chưa
 * đọc) và đánh dấu đã đọc. Gửi email thật qua Spring Mail thuộc M37.
 */
@Repository
public class ThongBaoRepository {

    private static final String INSERT = """
            INSERT INTO thong_bao
                (account_id, application_id, channel, title, content, status, sent_at,
                 created_at, updated_at)
            VALUES (?, ?, CAST(? AS kenh_thong_bao), ?, ?, CAST(? AS trang_thai_thong_bao), ?,
                    ?, ?)
            RETURNING notif_id
            """;

    /**
     * M36/M-06 — thông báo trong hệ thống của một tài khoản, mới nhất trước. Chỉ lấy kênh
     * `IN_APP` (email là kênh song song, không hiện trên chuông); `jobId` lấy qua hồ sơ ứng tuyển
     * để giao diện mở đúng tin. `unreadOnly = true` chỉ trả thông báo chưa đọc.
     */
    private static final String SELECT_IN_APP = """
            SELECT n.notif_id, n.application_id, a.job_id, n.title, n.content,
                   n.created_at, n.read_at
            FROM thong_bao n
            LEFT JOIN ho_so_ung_tuyen a ON a.application_id = n.application_id
            WHERE n.account_id = ? AND n.channel = 'IN_APP'
              AND (CAST(? AS boolean) = FALSE OR n.read_at IS NULL)
            ORDER BY n.created_at DESC, n.notif_id DESC
            LIMIT ? OFFSET ?
            """;

    private static final String COUNT_IN_APP = """
            SELECT COUNT(*)
            FROM thong_bao
            WHERE account_id = ? AND channel = 'IN_APP'
              AND (CAST(? AS boolean) = FALSE OR read_at IS NULL)
            """;

    private static final String COUNT_UNREAD = """
            SELECT COUNT(*)
            FROM thong_bao
            WHERE account_id = ? AND channel = 'IN_APP' AND read_at IS NULL
            """;

    /**
     * M36 — đánh dấu đã đọc; `COALESCE` giữ thời điểm đọc lần đầu nên gọi lại là idempotent.
     * Điều kiện `account_id` biến thông báo của người khác thành không tìm thấy (404).
     */
    private static final String MARK_READ = """
            UPDATE thong_bao
               SET read_at = COALESCE(read_at, ?), updated_at = ?
             WHERE notif_id = ? AND account_id = ? AND channel = 'IN_APP'
            RETURNING notif_id, read_at
            """;

    /** M37 — email gửi thành công: `QUEUED` → `SENT` kèm thời điểm gửi. */
    private static final String MARK_SENT = """
            UPDATE thong_bao
               SET status = 'SENT', sent_at = ?, updated_at = ?
             WHERE notif_id = ? AND channel = 'EMAIL'
            """;

    /** M37 — gửi email thất bại: `QUEUED` → `FAILED` (giữ `sent_at` trống). */
    private static final String MARK_FAILED = """
            UPDATE thong_bao
               SET status = 'FAILED', updated_at = ?
             WHERE notif_id = ? AND channel = 'EMAIL'
            """;

    private final JdbcTemplate jdbcTemplate;

    public ThongBaoRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Thêm một thông báo và trả {@code notif_id}. {@code sentAt == null} nghĩa là chưa gửi được
     * (trạng thái {@code FAILED} hoặc còn {@code QUEUED}).
     */
    public Long insert(Long accountId,
                       Long applicationId,
                       KenhThongBao channel,
                       String title,
                       String content,
                       TrangThaiThongBao status,
                       OffsetDateTime sentAt,
                       OffsetDateTime now) {
        return jdbcTemplate.queryForObject(
                INSERT,
                Long.class,
                accountId,
                applicationId,
                channel.name(),
                title,
                content,
                status.name(),
                sentAt,
                now,
                now);
    }

    /** M36 — một trang thông báo trong hệ thống của tài khoản. */
    public List<ThongBaoRow> findInApp(Long accountId, boolean unreadOnly, int limit, long offset) {
        return jdbcTemplate.query(
                SELECT_IN_APP,
                (resultSet, rowNum) -> new ThongBaoRow(
                        resultSet.getLong("notif_id"),
                        resultSet.getObject("application_id", Long.class),
                        resultSet.getObject("job_id", Long.class),
                        resultSet.getString("title"),
                        resultSet.getString("content"),
                        resultSet.getObject("created_at", OffsetDateTime.class),
                        resultSet.getObject("read_at", OffsetDateTime.class)),
                accountId,
                unreadOnly,
                limit,
                offset);
    }

    /** M36 — tổng số thông báo trong hệ thống theo bộ lọc, để tính số trang. */
    public long countInApp(Long accountId, boolean unreadOnly) {
        Long count = jdbcTemplate.queryForObject(
                COUNT_IN_APP, Long.class, accountId, unreadOnly);
        return count == null ? 0L : count;
    }

    /** M36 — số thông báo chưa đọc cho biểu tượng chuông. */
    public long countUnread(Long accountId) {
        Long count = jdbcTemplate.queryForObject(COUNT_UNREAD, Long.class, accountId);
        return count == null ? 0L : count;
    }

    /** M36 — trả rỗng khi thông báo không tồn tại hoặc thuộc tài khoản khác. */
    public Optional<ThongBaoReadRow> markRead(Long notifId, Long accountId, OffsetDateTime now) {
        List<ThongBaoReadRow> rows = jdbcTemplate.query(
                MARK_READ,
                (resultSet, rowNum) -> new ThongBaoReadRow(
                        resultSet.getLong("notif_id"),
                        resultSet.getObject("read_at", OffsetDateTime.class)),
                now,
                now,
                notifId,
                accountId);
        return rows.stream().findFirst();
    }

    /** M37 — ghi nhận email đã gửi thành công. */
    public int markSent(Long notifId, OffsetDateTime now) {
        return jdbcTemplate.update(MARK_SENT, now, now, notifId);
    }

    /** M37 — ghi nhận email gửi thất bại. */
    public int markFailed(Long notifId, OffsetDateTime now) {
        return jdbcTemplate.update(MARK_FAILED, now, notifId);
    }

    public record ThongBaoRow(
            Long notifId,
            Long applicationId,
            Long jobId,
            String title,
            String content,
            OffsetDateTime createdAt,
            OffsetDateTime readAt
    ) {
    }

    public record ThongBaoReadRow(
            Long notifId,
            OffsetDateTime readAt
    ) {
    }
}
