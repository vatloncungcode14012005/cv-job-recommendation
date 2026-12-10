package vn.tuyendung.backend.employer.service;

import java.time.Instant;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.employer.dto.HoSoCongTyDTO;
import vn.tuyendung.backend.employer.dto.HoSoCongTyResult;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.exception.IndustryNotValidException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;

@Service
@Slf4j
@RequiredArgsConstructor
public class CongTyService {

    private final CongTyRepository congTyRepository;
    private final TaiKhoanRepository taiKhoanRepository;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public Optional<HoSoCongTyDTO> getHoSo(Long accountId) {
        return congTyRepository.findByAccountId(accountId).map(this::toDTO);
    }

    @Transactional
    public HoSoCongTyResult capNhatHoSo(Long accountId, HoSoCongTyDTO dto) {
        TaiKhoan account = taiKhoanRepository.findById(accountId)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.NOT_FOUND,
                        "AUTH_ACCOUNT_NOT_FOUND",
                        "Không tìm thấy tài khoản."
                ));

        if (account.getRole() != VaiTroTaiKhoan.EMPLOYER) {
            throw new AccessDeniedException(
                    "Chỉ tài khoản nhà tuyển dụng được phép cập nhật hồ sơ công ty."
            );
        }

        if (dto.getIndustryId() != null) {
            validateIndustry(dto.getIndustryId());
        }

        Optional<CongTy> existing = congTyRepository.findByAccountId(accountId);
        CongTy entity = existing.orElseGet(CongTy::new);
        Instant now = Instant.now();

        if (existing.isEmpty()) {
            entity.setAccountId(accountId);
            entity.setCreatedAt(now);
        } else {
            entity.setCompanyId(existing.get().getCompanyId());
            entity.setCreatedAt(existing.get().getCreatedAt());
        }

        entity.setName(dto.getName() != null ? dto.getName().trim() : null);
        entity.setWebsite(dto.getWebsite());
        entity.setAddress(dto.getAddress());
        entity.setDescription(dto.getDescription());
        entity.setLogoUrl(dto.getLogoUrl());
        entity.setIndustryId(dto.getIndustryId());
        entity.setCompanySize(dto.getCompanySize());
        entity.setUpdatedAt(now);

        CongTy saved = congTyRepository.save(entity);
        log.info("Lưu hồ sơ công ty company_id={} cho account_id={} (tạo mới={})",
                saved.getCompanyId(), accountId, existing.isEmpty());
        return new HoSoCongTyResult(toDTO(saved), existing.isEmpty());
    }

    public void validateIndustry(Long industryId) {
        if (!isIndustryValid(industryId)) {
            throw new IndustryNotValidException(
                    "industryId không hợp lệ (phải là ngành nghề INDUSTRY): " + industryId
            );
        }
    }

    private boolean isIndustryValid(Long industryId) {
        if (industryId == null) {
            return true;
        }

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM danh_muc WHERE type = 'INDUSTRY' AND category_id = ?",
                Integer.class,
                industryId
        );

        return count != null && count > 0;
    }

    private HoSoCongTyDTO toDTO(CongTy congTy) {
        HoSoCongTyDTO dto = new HoSoCongTyDTO();
        dto.setCompanyId(congTy.getCompanyId());
        dto.setAccountId(congTy.getAccountId());
        dto.setName(congTy.getName());
        dto.setWebsite(congTy.getWebsite());
        dto.setAddress(congTy.getAddress());
        dto.setDescription(congTy.getDescription());
        dto.setLogoUrl(congTy.getLogoUrl());
        dto.setIndustryId(congTy.getIndustryId());
        dto.setCompanySize(congTy.getCompanySize());
        dto.setCreatedAt(congTy.getCreatedAt());
        dto.setUpdatedAt(congTy.getUpdatedAt());
        return dto;
    }
}
