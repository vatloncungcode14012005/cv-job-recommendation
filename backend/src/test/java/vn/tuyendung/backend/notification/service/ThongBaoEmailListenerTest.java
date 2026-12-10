package vn.tuyendung.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.notification.repository.ThongBaoRepository;
import vn.tuyendung.backend.common.service.MailService;

@ExtendWith(MockitoExtension.class)
class ThongBaoEmailListenerTest {

    @Mock
    private MailService mailService;
    @Mock
    private ThongBaoRepository thongBaoRepository;

    private ThongBaoEmailListener listener;

    @Test
    void sendsEmailAndMarksSentOnSuccess() {
        listener = new ThongBaoEmailListener(mailService, thongBaoRepository);
        ThongBaoEmailEvent event = new ThongBaoEmailEvent(1L, "candidate@example.com",
                "Mời phỏng vấn", "Công ty ABC mời bạn phỏng vấn.");

        listener.onEmailQueued(event);

        verify(mailService).sendApplicationStatusEmail(
                eq(event.email()), eq(event.title()), eq(event.content()));
        verify(thongBaoRepository).markSent(eq(event.notifId()), any(OffsetDateTime.class));
    }

    @Test
    void marksFailedOnMailServiceException() {
        doThrow(new RuntimeException("SMTP timeout"))
                .when(mailService).sendApplicationStatusEmail(any(), any(), any());
        listener = new ThongBaoEmailListener(mailService, thongBaoRepository);
        ThongBaoEmailEvent event = new ThongBaoEmailEvent(1L, "candidate@example.com",
                "Mời phỏng vấn", "Công ty ABC mời bạn phỏng vấn.");

        listener.onEmailQueued(event);

        verify(mailService).sendApplicationStatusEmail(
                eq(event.email()), eq(event.title()), eq(event.content()));
        verify(thongBaoRepository).markFailed(eq(event.notifId()), any(OffsetDateTime.class));
    }

    @Test
    void doesNothingWhenEventIsNull() {
        listener = new ThongBaoEmailListener(mailService, thongBaoRepository);

        listener.onEmailQueued(null);

        verifyNoInteractions(mailService, thongBaoRepository);
    }
}
