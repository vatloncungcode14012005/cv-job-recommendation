package vn.tuyendung.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.auth.repository.ThongBaoRepository;

@ExtendWith(MockitoExtension.class)
class ThongBaoEmailListenerTest {

    private final ThongBaoRepository thongBaoRepository = org.mockito.Mockito.mock(ThongBaoRepository.class);
    private final MailService mailService = org.mockito.Mockito.mock(MailService.class);
    private final ThongBaoEmailListener listener = new ThongBaoEmailListener(mailService, thongBaoRepository);

    @Test
    void sendsEmailAndMarksSentWhenMailServiceSucceeds() {
        ThongBaoEmailEvent event = new ThongBaoEmailEvent(7L, "candidate@example.com",
                "Mời phỏng vấn", "Công ty ABC mời bạn tham gia phỏng vấn.");
        lenient().when(thongBaoRepository.markSent(anyLong(), any(OffsetDateTime.class))).thenReturn(1);

        listener.onEmailQueued(event);

        verify(mailService).sendApplicationStatusEmail(
                eq("candidate@example.com"), eq("Mời phỏng vấn"),
                contains("Công ty ABC mời bạn tham gia phỏng vấn."));
        verify(thongBaoRepository).markSent(eq(7L), any(OffsetDateTime.class));
        verifyNoMoreInteractions(mailService);
        verifyNoMoreInteractions(thongBaoRepository);
    }

    @Test
    void marksEmailFailedAndSwallowsWhenMailServiceThrows() {
        ThongBaoEmailEvent event = new ThongBaoEmailEvent(7L, "candidate@example.com",
                "Mời phỏng vấn", "Công ty ABC mời bạn tham gia phỏng vấn.");
        doThrow(new RuntimeException("SMTP connection refused"))
                .when(mailService).sendApplicationStatusEmail(anyString(), anyString(), anyString());
        lenient().when(thongBaoRepository.markFailed(anyLong(), any(OffsetDateTime.class))).thenReturn(1);

        assertThatCode(() -> listener.onEmailQueued(event))
                .doesNotThrowAnyException();

        verify(mailService).sendApplicationStatusEmail(
                eq("candidate@example.com"), eq("Mời phỏng vấn"),
                contains("Công ty ABC mời bạn tham gia phỏng vấn."));
        verify(thongBaoRepository).markFailed(eq(7L), any(OffsetDateTime.class));
        verifyNoMoreInteractions(mailService);
        verifyNoMoreInteractions(thongBaoRepository);
    }
}
