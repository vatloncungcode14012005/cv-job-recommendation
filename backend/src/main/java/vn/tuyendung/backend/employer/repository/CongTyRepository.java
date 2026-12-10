package vn.tuyendung.backend.employer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import vn.tuyendung.backend.employer.entity.CongTy;

import java.util.Optional;

@Repository
public interface CongTyRepository extends JpaRepository<CongTy, Long> {
    Optional<CongTy> findByAccountId(Long accountId);
    boolean existsByAccountId(Long accountId);
}
