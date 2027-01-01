package vn.tuyendung.backend.job.repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.job.entity.TrangThaiTin;

@Repository
public interface TinTuyenDungRepository extends JpaRepository<TinTuyenDung, Long> {

    Optional<TinTuyenDung> findByJobIdAndCompanyId(Long jobId, Long companyId);

    /** M24 — danh sách tin của công ty, ưu tiên tin nhiều hồ sơ ứng tuyển (bỏ WITHDRAWN) trước. */
    @Query(
            value = """
                    SELECT t.*
                    FROM tin_tuyen_dung t
                    LEFT JOIN (
                        SELECT job_id, COUNT(*) AS app_count
                        FROM ho_so_ung_tuyen
                        WHERE status <> 'WITHDRAWN'
                        GROUP BY job_id
                    ) a ON a.job_id = t.job_id
                    WHERE t.company_id = :companyId
                    ORDER BY COALESCE(a.app_count, 0) DESC, t.updated_at DESC, t.job_id DESC
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM tin_tuyen_dung t
                    WHERE t.company_id = :companyId
                    """,
            nativeQuery = true
    )
    Page<TinTuyenDung> findByCompanyIdOrderByApplicationCountDesc(
            @Param("companyId") Long companyId, Pageable pageable);

    /** M24 — danh sách tin của công ty lọc theo trạng thái, ưu tiên tin nhiều hồ sơ ứng tuyển trước. */
    @Query(
            value = """
                    SELECT t.*
                    FROM tin_tuyen_dung t
                    LEFT JOIN (
                        SELECT job_id, COUNT(*) AS app_count
                        FROM ho_so_ung_tuyen
                        WHERE status <> 'WITHDRAWN'
                        GROUP BY job_id
                    ) a ON a.job_id = t.job_id
                    WHERE t.company_id = :companyId
                      AND t.status = CAST(:status AS trang_thai_tin)
                    ORDER BY COALESCE(a.app_count, 0) DESC, t.updated_at DESC, t.job_id DESC
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM tin_tuyen_dung t
                    WHERE t.company_id = :companyId
                      AND t.status = CAST(:status AS trang_thai_tin)
                    """,
            nativeQuery = true
    )
    Page<TinTuyenDung> findByCompanyIdAndStatusOrderByApplicationCountDesc(
            @Param("companyId") Long companyId,
            @Param("status") String status,
            Pageable pageable);

    /** M25 — danh sách tin theo trạng thái cho quản trị viên. Tin chờ duyệt sắp theo ngày gửi tăng dần. */
    Page<TinTuyenDung> findByStatusOrderBySubmittedAtAscJobIdAsc(TrangThaiTin status, Pageable pageable);

    /** M40 — đếm tin theo trạng thái. */
    long countByStatus(TrangThaiTin status);

    /** M27/FR-15 — dùng cho tác vụ thử lại phân tích tin còn thiếu vector (job-analysis-retry). */
    List<TinTuyenDung> findByStatus(TrangThaiTin status);

    /**
     * M41/QT-15 (BR-07) — mã các tin đã duyệt có hạn nộp đã qua, để vừa đóng vừa đánh dấu
     * cache gợi ý liên quan là hết hạn.
     */
    @Query("""
            SELECT t.jobId
              FROM TinTuyenDung t
             WHERE t.status = :approved
               AND t.deadline IS NOT NULL
               AND t.deadline < :today
             ORDER BY t.jobId
            """)
    List<Long> findHetHanJobIds(@Param("approved") TrangThaiTin approved,
                                @Param("today") LocalDate today);

    /** M41/QT-15 — chuyển các tin đã duyệt quá hạn nộp sang trạng thái đã đóng. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE TinTuyenDung t
               SET t.status = :closed, t.updatedAt = :now
             WHERE t.status = :approved
               AND t.deadline IS NOT NULL
               AND t.deadline < :today
            """)
    int dongTinHetHan(@Param("approved") TrangThaiTin approved,
                      @Param("closed") TrangThaiTin closed,
                      @Param("today") LocalDate today,
                      @Param("now") OffsetDateTime now);
}
