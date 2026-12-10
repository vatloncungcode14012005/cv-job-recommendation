package vn.tuyendung.backend.candidate.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;

import java.util.Optional;

public interface HoSoUngVienRepository extends JpaRepository<HoSoUngVien, Long> {

    Optional<HoSoUngVien> findByTaiKhoan(TaiKhoan taiKhoan);

    Optional<HoSoUngVien> findByTaiKhoanAccountId(Long accountId);
}
