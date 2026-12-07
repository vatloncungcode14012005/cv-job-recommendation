package vn.tuyendung.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class SmtpMailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private MimeMessage message;

    private SmtpMailService service;

    @BeforeEach
    void setUp() {
        service = new SmtpMailService(mailSender, "noreply@example.com", "https://tuyendung.vn");
        when(mailSender.createMimeMessage()).thenReturn(message);
    }

    @Test
    void sendApplicationStatusEmailBuildsUtf8MessageWithFromAndRecipient() throws Exception {
        service.sendApplicationStatusEmail(
                "candidate@example.com",
                "Mời phỏng vấn",
                "Công ty ABC mời bạn tham gia phỏng vấn.");

        verify(message).setRecipient(any(), any(InternetAddress.class));
        verify(message).setFrom(any(InternetAddress.class));
        verify(message).setSubject("Mời phỏng vấn", "UTF-8");
        verify(message).setText(
                "Công ty ABC mời bạn tham gia phỏng vấn.\n\nTrân trọng,\nWebsite tuyển dụng gợi ý việc làm",
                "UTF-8");
        verify(mailSender).send(message);
        verifyNoMoreInteractions(mailSender);
        verify(message, times(1)).setRecipient(any(), any(InternetAddress.class));
    }

    @Test
    void sendApplicationStatusEmailThrowsWhenMessageConstructionFails() throws Exception {
        MessagingException constructionFailure = new MessagingException("SMTP refused");
        doThrow(constructionFailure).when(message).setRecipient(any(), any());

        assertThatThrownBy(() -> service
                .sendApplicationStatusEmail("candidate@example.com", "Mời phỏng vấn", "nội dung"))
                .isInstanceOf(IllegalStateException.class)
                .satisfies(exception -> {
                    assertThat(exception.getMessage()).contains("Không dựng được email gửi tới");
                    assertThat(exception.getCause()).isSameAs(constructionFailure);
                });
    }
}
