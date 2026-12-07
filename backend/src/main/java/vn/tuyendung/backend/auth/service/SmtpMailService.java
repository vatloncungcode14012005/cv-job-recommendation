package vn.tuyendung.backend.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * M37 / FR-26, NFR-09 — gửi email thật qua Spring Mail (SMTP). Chỉ được tạo bean khi
 * {@code app.mail.enabled=true}; ngược lại {@link LoggingMailService} ghi log để chạy local
 * không cần cấu hình SMTP. Cấu hình nhà cung cấp nằm ở {@code spring.mail.*} nên dùng được
 * SMTP của Gmail, SendGrid, Resend, Mailgun… mà không đổi mã.
 */
@Service
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class SmtpMailService implements MailService {

    private final JavaMailSender mailSender;
    private final String from;
    private final String publicUrl;

    public SmtpMailService(JavaMailSender mailSender,
                           @Value("${app.mail.from}") String from,
                           @Value("${app.public-url}") String publicUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.publicUrl = publicUrl;
    }

    @Override
    public void sendVerificationEmail(String to, String rawToken) {
        String link = publicUrl + "/api/v1/auth/verify-email?token=" + rawToken;
        gui(to, "Xác thực email đăng ký tài khoản",
                "Chào bạn,\n\n"
                        + "Vui lòng bấm liên kết sau để xác thực email và kích hoạt tài khoản:\n"
                        + link + "\n\n"
                        + "Nếu bạn không đăng ký tài khoản này, hãy bỏ qua email.\n\n"
                        + "Trân trọng,\nWebsite tuyển dụng gợi ý việc làm");
    }

    @Override
    public void sendPasswordResetEmail(String to, String rawToken) {
        String link = publicUrl + "/reset-password?token=" + rawToken;
        gui(to, "Đặt lại mật khẩu",
                "Chào bạn,\n\n"
                        + "Bấm liên kết sau để đặt lại mật khẩu:\n"
                        + link + "\n\n"
                        + "Liên kết có thời hạn. Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email.\n\n"
                        + "Trân trọng,\nWebsite tuyển dụng gợi ý việc làm");
    }

    @Override
    public void sendApplicationStatusEmail(String to, String title, String content) {
        gui(to, title, content + "\n\nTrân trọng,\nWebsite tuyển dụng gợi ý việc làm");
    }

    /** Dựng và gửi một email văn bản UTF-8; lỗi cấu hình/gửi ném ra cho nơi gọi ghi nhận. */
    private void gui(String to, String subject, String body) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, false);
        } catch (MessagingException exception) {
            throw new IllegalStateException("Không dựng được email gửi tới " + to + ".", exception);
        }
        mailSender.send(message);
    }
}
