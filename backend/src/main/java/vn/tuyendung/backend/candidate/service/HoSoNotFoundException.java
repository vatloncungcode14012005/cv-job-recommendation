package vn.tuyendung.backend.candidate.service;

import org.springframework.http.HttpStatus;

public class HoSoNotFoundException extends RuntimeException {
    public HoSoNotFoundException(Long accountId) {
        super("Không tìm thấy hồ sơ cho tài khoản: " + accountId);
    }
}
