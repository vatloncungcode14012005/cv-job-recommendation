package vn.tuyendung.backend.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * M37 — bản ghi log dùng khi chưa cấu hình SMTP ({@code app.mail.enabled=false}, mặc định),
 * nhờ vậy môi trường local/test vẫn chạy được mà không cần tài khoản email.
 */
@Service
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingMailService implements MailService {

    private static final Logger log = LoggerFactory.getLogger(LoggingMailService.class);

    private final String publicUrl;

    public LoggingMailService(@Value("${app.public-url}") String publicUrl) {
        this.publicUrl = publicUrl == null ? "" : publicUrl.replaceAll("/+$", "");
    }

    @Override
    public void sendVerificationEmail(String to, String rawToken) {
        String verificationLink = publicUrl + "/api/v1/auth/verify-email?token=" + rawToken;
        log.info("Email xác thực cho {}: {}", to, verificationLink);
    }

    @Override
    public void sendPasswordResetEmail(String to, String rawToken) {
        String resetLink = publicUrl + "/reset-password?token=" + rawToken;
        log.info("Email đặt lại mật khẩu cho {}: {}", to, resetLink);
    }

    /**
     * M31 — hiện chỉ ghi log (chưa cấu hình SMTP); M37 thay bằng Spring Mail thật mà không
     * phải sửa nơi gọi.
     */
    @Override
    public void sendApplicationStatusEmail(String to, String title, String content) {
        log.info("Email thông báo trạng thái hồ sơ cho {} — {}: {}", to, title, content);
    }
}
