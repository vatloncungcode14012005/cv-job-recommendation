package vn.tuyendung.backend.candidate.service;

import org.springframework.http.HttpStatus;
import vn.tuyendung.backend.auth.exception.AuthException;

public class HoSoDaTonTaiException extends RuntimeException {
    public HoSoDaTonTaiException(Long accountId) {
        super("Hồ sơ đã tồn tại cho tài khoản: " + accountId);
    }
}
