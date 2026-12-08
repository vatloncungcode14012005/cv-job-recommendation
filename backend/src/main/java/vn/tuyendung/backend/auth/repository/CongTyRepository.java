package vn.tuyendung.backend.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import vn.tuyendung.backend.auth.entity.CongTy;

import java.util.Optional;

@Repository
public interface CongTyRepository extends JpaRepository<CongTy, Long> {
    Optional<CongTy> findByAccountId(Long accountId);
    boolean existsByAccountId(Long accountId);
}
