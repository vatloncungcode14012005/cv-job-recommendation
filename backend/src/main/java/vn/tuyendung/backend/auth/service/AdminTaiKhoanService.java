package vn.tuyendung.backend.auth.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.auth.dto.AdminTaiKhoanDetailResponse;
import vn.tuyendung.backend.auth.dto.AdminTaiKhoanListItemResponse;
import vn.tuyendung.backend.auth.dto.AdminTaiKhoanStatusRequest;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;

/**
 * M38 — quản trị viên quản lý tài khoản: xem danh sách, chi tiết, khóa/mở khóa.
 * Chặn admin khóa hoặc mở khóa chính mình (AUTH_CANNOT_LOCK_OWN_ACCOUNT, 403).
 * Chỉ cho phép chuyển đổi ACTIVE ↔ LOCKED; trạng thái khác không đổi được (409).
 * Phép đổi sang trạng thái hiện tại là idempotent (không ghi DB).
 */
@Service
@RequiredArgsConstructor
public class AdminTaiKhoanService {

    private final TaiKhoanRepository taiKhoanRepository;

    @Transactional(readOnly = true)
    public Page<AdminTaiKhoanListItemResponse> list(
            VaiTroTaiKhoan role,
            TrangThaiTaiKhoan status,
            Pageable pageable) {
        return taiKhoanRepository
                .search(role == null ? null : role.name(),
                        status == null ? null : status.name(),
                        pageable)
                .map(this::toListItem);
    }

    @Transactional(readOnly = true)
    public AdminTaiKhoanDetailResponse getDetail(Long accountId) {
        TaiKhoan account = taiKhoanRepository.findById(accountId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND,
                        "AUTH_ACCOUNT_NOT_FOUND", "Không tìm thấy tài khoản."));
        return toDetail(account);
    }

    @Transactional
    public void capNhatTrangThai(Long accountId, Long adminId,
                                 AdminTaiKhoanStatusRequest request) {
        if (request.newStatus() == null) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "AUTH_INVALID_REQUEST", "Vui lòng chọn trạng thái.");
        }

        TaiKhoan account = taiKhoanRepository.findById(accountId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND,
                        "AUTH_ACCOUNT_NOT_FOUND", "Không tìm thấy tài khoản."));

        // Chặn admin thao tác chính mình
        if (account.getAccountId().equals(adminId)) {
            throw new AuthException(HttpStatus.FORBIDDEN,
                    "AUTH_CANNOT_LOCK_OWN_ACCOUNT",
                    "Không thể thay đổi trạng thái tài khoản của chính bạn.");
        }

        TrangThaiTaiKhoan current = account.getStatus();
        TrangThaiTaiKhoan newStatus = request.newStatus();

        if (current == newStatus) {
            return;
        }

        if (current != TrangThaiTaiKhoan.ACTIVE
                && current != TrangThaiTaiKhoan.LOCKED) {
            throw new AuthException(HttpStatus.CONFLICT,
                    "AUTH_INVALID_STATUS_TRANSITION",
                    "Không thể thay đổi trạng thái tài khoản hiện tại.");
        }
        if (newStatus != TrangThaiTaiKhoan.ACTIVE
                && newStatus != TrangThaiTaiKhoan.LOCKED) {
            throw new AuthException(HttpStatus.CONFLICT,
                    "AUTH_INVALID_STATUS_TRANSITION",
                    "Chỉ cho phép bật/khóa tài khoản (ACTIVE / LOCKED).");
        }

        account.setStatus(newStatus);
        taiKhoanRepository.save(account);
    }

    private AdminTaiKhoanListItemResponse toListItem(TaiKhoan account) {
        return new AdminTaiKhoanListItemResponse(
                account.getAccountId(),
                account.getEmail(),
                account.getRole(),
                account.getStatus(),
                account.getLastLoginAt(),
                account.getCreatedAt());
    }

    private AdminTaiKhoanDetailResponse toDetail(TaiKhoan account) {
        return new AdminTaiKhoanDetailResponse(
                account.getAccountId(),
                account.getEmail(),
                account.getRole(),
                account.getStatus(),
                account.getLastLoginAt(),
                account.getCreatedAt());
    }
}
