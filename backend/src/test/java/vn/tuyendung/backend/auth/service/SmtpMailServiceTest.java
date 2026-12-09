package vn.tuyendung.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class SmtpMailServiceTest {

    private static final String PUBLIC_URL = "https://tuyendung.example.com/";

    @Mock
    private JavaMailSender mailSender;

    @Test
    void sendsApplicationStatusEmail() {
        SmtpMailService service = new SmtpMailService(mailSender, "no-reply@example.com", PUBLIC_URL);

        service.sendApplicationStatusEmail("user@example.com", "Mời phỏng vấn",
                "Công ty ABC mời bạn phỏng vấn.");

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void logsAndThrowsWhenMailSenderFails() {
        doThrow(new MailSendException("SMTP timeout"))
                .when(mailSender).send(any(SimpleMailMessage.class));
        SmtpMailService service = new SmtpMailService(mailSender, "no-reply@example.com", PUBLIC_URL);

        assertThatThrownBy(() -> service.sendApplicationStatusEmail("user@example.com",
                "Mời phỏng vấn", "Công ty ABC mời bạn phỏng vấn."))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Không gửi được email thông báo");

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendsVerificationEmailWithConfiguredPublicUrl() {
        SmtpMailService service = new SmtpMailService(mailSender, "no-reply@example.com", PUBLIC_URL);

        service.sendVerificationEmail("user@example.com", "TOKEN123");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        String body = captor.getValue().getText();
        assertThat(body).contains("https://tuyendung.example.com/api/v1/auth/verify-email?token=TOKEN123");
        assertThat(body).doesNotContain("http://localhost/");
    }

    @Test
    void sendsPasswordResetEmailWithConfiguredPublicUrl() {
        SmtpMailService service = new SmtpMailService(mailSender, "no-reply@example.com", PUBLIC_URL);

        service.sendPasswordResetEmail("user@example.com", "RESET_TOKEN");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        String body = captor.getValue().getText();
        assertThat(body).contains("https://tuyendung.example.com/reset-password?token=RESET_TOKEN");
        assertThat(body).doesNotContain("http://localhost/");
    }
}
