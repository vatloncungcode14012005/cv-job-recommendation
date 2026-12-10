package vn.tuyendung.backend.recommendation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tuyendung.backend.recommendation.entity.KetQuaGoiY;

import java.time.OffsetDateTime;
import java.util.Collection;

public interface KetQuaGoiYRepository extends JpaRepository<KetQuaGoiY, Long> {

    /**
     * Đánh dấu toàn bộ gợi ý đã lưu của hồ sơ là hết hạn (cần tính lại).
     * Giữ nguyên bản ghi để đối chiếu lịch sử; tầng gợi ý chỉ dùng bản ghi có expires_at > now().
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE KetQuaGoiY k
               SET k.expiresAt = :now, k.updatedAt = :now
             WHERE k.hoSo.profileId = :profileId
               AND (k.expiresAt IS NULL OR k.expiresAt > :now)
            """)
    int danhDauCanTinhLai(@Param("profileId") Long profileId, @Param("now") OffsetDateTime now);

    /**
     * Đánh dấu toàn bộ gợi ý đã lưu cho một tin là hết hạn (cần tính lại) khi tin bị đóng,
     * để tin đã đóng không còn xuất hiện trong kết quả gợi ý cũ.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE KetQuaGoiY k
               SET k.expiresAt = :now, k.updatedAt = :now
             WHERE k.jobId = :jobId
               AND (k.expiresAt IS NULL OR k.expiresAt > :now)
            """)
    int danhDauCanTinhLaiTheoJob(@Param("jobId") Long jobId, @Param("now") OffsetDateTime now);

    /**
     * M41/QT-15 — đánh dấu gợi ý đã lưu của nhiều tin (tin vừa bị đóng do hết hạn) là hết hạn
     * trong một câu lệnh. Chỉ gọi với danh sách khác rỗng.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE KetQuaGoiY k
               SET k.expiresAt = :now, k.updatedAt = :now
             WHERE k.jobId IN :jobIds
               AND (k.expiresAt IS NULL OR k.expiresAt > :now)
            """)
    int danhDauCanTinhLaiTheoJobs(@Param("jobIds") Collection<Long> jobIds,
                                  @Param("now") OffsetDateTime now);
}
