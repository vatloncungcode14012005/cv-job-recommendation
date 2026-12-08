package vn.tuyendung.backend.auth.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;

import java.util.Optional;

public interface TaiKhoanRepository extends JpaRepository<TaiKhoan, Long> {

    Optional<TaiKhoan> findByEmailIgnoreCase(String email);

    Optional<TaiKhoan> findByVerifyToken(String verifyToken);

    Optional<TaiKhoan> findByResetToken(String resetToken);

    boolean existsByEmailIgnoreCase(String email);

    // Tham số String + cast cột về text: PostgreSQL không so sánh trực tiếp cột ENUM với
    // tham số varchar, và cũng không suy ra kiểu khi tham số là NULL.
    @Query("SELECT t FROM TaiKhoan t "
            + "WHERE (:role IS NULL OR cast(t.role as string) = :role) "
            + "AND (:status IS NULL OR cast(t.status as string) = :status)")
    Page<TaiKhoan> search(@Param("role") String role,
                          @Param("status") String status,
                          Pageable pageable);

    /** M40 — đếm tài khoản theo vai trò và trạng thái. */
    long countByRoleAndStatus(VaiTroTaiKhoan role, TrangThaiTaiKhoan status);

    /** M40 — đếm tài khoản theo vai trò (mọi trạng thái). */
    long countByRole(VaiTroTaiKhoan role);
}
