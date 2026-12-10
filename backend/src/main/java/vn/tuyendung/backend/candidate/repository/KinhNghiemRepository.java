package vn.tuyendung.backend.candidate.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tuyendung.backend.candidate.entity.KinhNghiem;

import java.util.List;

public interface KinhNghiemRepository extends JpaRepository<KinhNghiem, Long> {

    List<KinhNghiem> findByHoSoProfileIdOrderByStartDateDescExpIdDesc(Long profileId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from KinhNghiem k where k.hoSo.profileId = :profileId")
    int deleteByProfile(@Param("profileId") Long profileId);
}
