package vn.tuyendung.backend.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import vn.tuyendung.backend.auth.entity.Cv;
import vn.tuyendung.backend.auth.entity.TrangThaiTrichXuat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface CvRepository extends JpaRepository<Cv, Long> {

    long countByHoSoProfileIdAndDeletedAtIsNull(Long profileId);

    Optional<Cv> findFirstByHoSoProfileIdAndDeletedAtIsNullAndChecksum(Long profileId, String checksum);

    Optional<Cv> findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(Long cvId, Long profileId);

    @Query("select c from Cv c join fetch c.hoSo where c.cvId = :cvId")
    Optional<Cv> findByIdWithProfile(@Param("cvId") Long cvId);

    /** Danh sách CV chưa xoá của hồ sơ, CV chính lên đầu rồi mới tới CV mới nhất. */
    @Query("""
            select c from Cv c
            where c.hoSo.profileId = :profileId and c.deletedAt is null
            order by c.isPrimary desc, c.uploadedAt desc, c.cvId desc
            """)
    List<Cv> findActiveByProfile(@Param("profileId") Long profileId);

    @Query("""
            select c from Cv c
            where c.hoSo.profileId = :profileId and c.isPrimary = true and c.deletedAt is null
            """)
    Optional<Cv> findPrimary(@Param("profileId") Long profileId);

    /** Các CV còn lại (trừ CV đang xoá), cũ nhất trước — dùng để tự gán CV chính. */
    @Query("""
            select c from Cv c
            where c.hoSo.profileId = :profileId and c.deletedAt is null and c.cvId <> :cvId
            order by c.uploadedAt asc, c.cvId asc
            """)
    List<Cv> findActiveExcept(@Param("profileId") Long profileId, @Param("cvId") Long cvId);

    /** Ghi kết quả trích xuất bằng câu UPDATE ngắn. */
    @Transactional
    @Modifying
    @Query("""
            update Cv c
            set c.extractionStatus = :status, c.extractedText = :text, c.updatedAt = :now
            where c.cvId = :cvId and c.deletedAt is null
            """)
    int updateExtractionResult(@Param("cvId") Long cvId,
                               @Param("status") TrangThaiTrichXuat status,
                               @Param("text") String text,
                               @Param("now") OffsetDateTime now);

    /** Có CV (và đã trích xuất) thì hồ sơ không còn "Chưa có CV". */
    @Transactional
    @Modifying
    @Query(value = """
            update ho_so_ung_vien h
               set profile_status = 'PENDING_CONFIRM', updated_at = now()
             where h.profile_id = (select c.profile_id from cv c where c.cv_id = :cvId)
               and h.profile_status = 'NO_CV'
            """, nativeQuery = true)
    int markProfilePendingConfirm(@Param("cvId") Long cvId);

    /** M40 — tổng CV chưa xoá (để làm chỉ số tổng CV đã tải). */
    @Query("SELECT COUNT(c) FROM Cv c WHERE c.deletedAt IS NULL")
    long countActive();
}
