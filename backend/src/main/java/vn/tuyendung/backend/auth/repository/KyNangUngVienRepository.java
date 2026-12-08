package vn.tuyendung.backend.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tuyendung.backend.auth.entity.KyNangUngVien;

import java.util.List;

public interface KyNangUngVienRepository extends JpaRepository<KyNangUngVien, Long> {

    List<KyNangUngVien> findByHoSoProfileIdOrderBySkillNameAsc(Long profileId);

    long countByHoSoProfileId(Long profileId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from KyNangUngVien k where k.hoSo.profileId = :profileId")
    int deleteByProfile(@Param("profileId") Long profileId);
}
