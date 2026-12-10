package vn.tuyendung.backend.employer.service;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import vn.tuyendung.backend.employer.exception.CongTyNotFoundException;

import lombok.extern.slf4j.Slf4j;

@RestControllerAdvice
@Slf4j
public class ExceptionHandleService {

    @ExceptionHandler(CongTyNotFoundException.class)
    public ResponseEntity<String> handleCongTyNotFound(CongTyNotFoundException ex) {
        log.error("Không tìm thấy hồ sơ công ty: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }
}
