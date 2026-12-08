package vn.tuyendung.backend.auth.security;

import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;

public record AuthenticatedUser(
        Long accountId,
        String email,
        VaiTroTaiKhoan role
) {
    public TaiKhoan toTaiKhoan() {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(accountId);
        account.setEmail(email);
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }
}
