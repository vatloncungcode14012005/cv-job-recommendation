package vn.tuyendung.backend.auth.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import vn.tuyendung.backend.auth.entity.TinKyNang;

@Repository
public interface TinKyNangRepository extends JpaRepository<TinKyNang, TinKyNang.TinKyNangId> {

    List<TinKyNang> findByJobId(Long jobId);

    long countByJobId(Long jobId);

    /**
     * Xoá ngay bằng một câu SQL (không qua hàng đợi flush) để có thể chèn lại danh sách mới
     * trong cùng transaction mà không vướng khóa chính ghép.
     */
    @Modifying
    @Query("delete from TinKyNang k where k.jobId = :jobId")
    void deleteByJobId(@Param("jobId") Long jobId);
}
