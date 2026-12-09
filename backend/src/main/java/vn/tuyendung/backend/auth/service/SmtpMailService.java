package vn.tuyendung.backend.auth.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;

/**
 * M37 — triển khai thật {@link MailService} dùng Spring Mail (Jakarta Mail over SMTP).
 * Bean này chỉ được đăng ký khi {@code app.mail.enabled=true}; khi tắt sẽ dùng
 * {@link LoggingMailService} thay thế nên môi trường local/test vẫn chạy được.
 */
@Service
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
@Slf4j
public class SmtpMailService implements MailService {

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final String publicUrl;

    public SmtpMailService(JavaMailSender mailSender,
                           @Value("${app.mail.from}") String fromAddress,
                           @Value("${app.public-url}") String publicUrl) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.publicUrl = publicUrl == null ? "" : publicUrl.replaceAll("/+$", "");
    }

    @Override
    public void sendVerificationEmail(String to, String rawToken) {
        String link = this.publicUrl + "/api/v1/auth/verify-email?token=" + rawToken;
        send(to, "Xác thực địa chỉ email", "Vui lòng xác thực email bằng liên kết: " + link);
    }

    @Override
    public void sendPasswordResetEmail(String to, String rawToken) {
        String link = this.publicUrl + "/reset-password?token=" + rawToken;
        send(to, "Đặt lại mật khẩu", "Vui lòng đặt lại mật khẩu bằng liên kết: " + link);
    }

    /** M31/FR-26 — email thông báo trạng thái hồ sơ ứng tuyển. */
    @Override
    public void sendApplicationStatusEmail(String to, String title, String content) {
        send(to, title, content);
    }

    private void send(String to, String title, String content) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(this.fromAddress);
        message.setTo(to);
        message.setSubject(title);
        message.setText(content);
        try {
            mailSender.send(message);
            log.info("Đã gửi email tới {} — {}", to, title);
        } catch (MailException exception) {
            log.error("Gửi email thất bại tới {}: {}", to, exception.getMessage(), exception);
            throw new RuntimeException("Không gửi được email thông báo: " + exception.getMessage(), exception);
        }
    }

}
