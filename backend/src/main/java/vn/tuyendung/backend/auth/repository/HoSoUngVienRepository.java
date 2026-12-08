package vn.tuyendung.backend.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.tuyendung.backend.auth.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;

import java.util.Optional;

public interface HoSoUngVienRepository extends JpaRepository<HoSoUngVien, Long> {

    Optional<HoSoUngVien> findByTaiKhoan(TaiKhoan taiKhoan);

    Optional<HoSoUngVien> findByTaiKhoanAccountId(Long accountId);
}
