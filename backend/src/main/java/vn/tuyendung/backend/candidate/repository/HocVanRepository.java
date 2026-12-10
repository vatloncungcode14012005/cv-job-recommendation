package vn.tuyendung.backend.candidate.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tuyendung.backend.candidate.entity.HocVan;

import java.util.List;

public interface HocVanRepository extends JpaRepository<HocVan, Long> {

    List<HocVan> findByHoSoProfileIdOrderByStartDateDescEduIdDesc(Long profileId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from HocVan h where h.hoSo.profileId = :profileId")
    int deleteByProfile(@Param("profileId") Long profileId);
}
