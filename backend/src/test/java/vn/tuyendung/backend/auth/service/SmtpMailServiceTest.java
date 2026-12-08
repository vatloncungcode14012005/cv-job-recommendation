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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import vn.tuyendung.backend.auth.service.SmtpMailService;

@ExtendWith(MockitoExtension.class)
class SmtpMailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    void sendsApplicationStatusEmail() {
        SmtpMailService service = new SmtpMailService(mailSender, "no-reply@example.com");

        service.sendApplicationStatusEmail("user@example.com", "Mời phỏng vấn",
                "Công ty ABC mời bạn phỏng vấn.");

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void logsAndThrowsWhenMailSenderFails() {
        doThrow(new MailSendException("SMTP timeout"))
                .when(mailSender).send(any(SimpleMailMessage.class));
        SmtpMailService service = new SmtpMailService(mailSender, "no-reply@example.com");

        assertThatThrownBy(() -> service.sendApplicationStatusEmail("user@example.com",
                "Mời phỏng vấn", "Công ty ABC mời bạn phỏng vấn."))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Không gửi được email thông báo");

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendsVerificationEmail() {
        SmtpMailService service = new SmtpMailService(mailSender, "no-reply@example.com");

        service.sendVerificationEmail("user@example.com", "TOKEN123");

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendsPasswordResetEmail() {
        SmtpMailService service = new SmtpMailService(mailSender, "no-reply@example.com");

        service.sendPasswordResetEmail("user@example.com", "RESET_TOKEN");

        verify(mailSender).send(any(SimpleMailMessage.class));
    }
}
