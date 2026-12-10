package vn.tuyendung.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import vn.tuyendung.backend.notification.dto.ThongBaoPageResponse;
import vn.tuyendung.backend.notification.dto.ThongBaoReadResponse;
import vn.tuyendung.backend.notification.entity.KenhThongBao;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.notification.entity.TrangThaiThongBao;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.EmployerNotificationTarget;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.NotificationTarget;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.notification.repository.ThongBaoRepository;
import vn.tuyendung.backend.notification.repository.ThongBaoRepository.ThongBaoReadRow;
import vn.tuyendung.backend.notification.repository.ThongBaoRepository.ThongBaoRow;

@ExtendWith(MockitoExtension.class)
class ThongBaoServiceTest {

    @Mock
    private HoSoUngTuyenRepository hoSoUngTuyenRepository;
    @Mock
    private ThongBaoRepository thongBaoRepository;
    @Mock
    private TaiKhoanRepository taiKhoanRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private ThongBaoService service;

    @BeforeEach
    void setUp() {
        service = new ThongBaoService(
                hoSoUngTuyenRepository, thongBaoRepository, taiKhoanRepository, eventPublisher);
    }

    @Test
    void createsInAppAndEmailNotificationsForInterview() {
        givenTargetAndCandidate();
        ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<OffsetDateTime> sentAtCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<ThongBaoEmailEvent> eventCaptor = ArgumentCaptor.forClass(ThongBaoEmailEvent.class);

        service.thongBaoDoiTrangThai(11L, TrangThaiUngTuyen.INTERVIEW, "Hẹn 9h sáng mai");

        verify(thongBaoRepository).insert(eq(7L), eq(11L), eq(KenhThongBao.IN_APP),
                eq("Mời phỏng vấn"), contentCaptor.capture(), eq(TrangThaiThongBao.SENT),
                sentAtCaptor.capture(), any());
        assertThat(sentAtCaptor.getValue()).isNotNull();
        assertThat(contentCaptor.getValue())
                .contains("Công ty ABC", "vị trí Backend Developer")
                .contains("Ghi chú từ nhà tuyển dụng: Hẹn 9h sáng mai");
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().notifId()).isNotNull();
        assertThat(eventCaptor.getValue().email()).isEqualTo("candidate@example.com");
        assertThat(eventCaptor.getValue().title()).isEqualTo("Mời phỏng vấn");
        assertThat(eventCaptor.getValue().content()).isEqualTo(contentCaptor.getValue());
        verify(thongBaoRepository).insert(eq(7L), eq(11L), eq(KenhThongBao.EMAIL),
                eq("Mời phỏng vấn"), eq(contentCaptor.getValue()),
                eq(TrangThaiThongBao.QUEUED), isNull(), any());
    }

    @Test
    void buildsContentForEachEmployerStatus() {
        givenTargetAndCandidate();
        ArgumentCaptor<String> titleCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<ThongBaoEmailEvent> eventCaptor = ArgumentCaptor.forClass(ThongBaoEmailEvent.class);

        service.thongBaoDoiTrangThai(11L, TrangThaiUngTuyen.HIRED, null);

        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().title()).isEqualTo("Chúc mừng! Bạn đã được nhận");
    }

    @Test
    void rejectionNotificationExplainsResult() {
        givenTargetAndCandidate();
        ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<ThongBaoEmailEvent> eventCaptor = ArgumentCaptor.forClass(ThongBaoEmailEvent.class);

        service.thongBaoDoiTrangThai(11L, TrangThaiUngTuyen.REJECTED, null);

        verify(thongBaoRepository).insert(eq(7L), eq(11L), eq(KenhThongBao.IN_APP),
                eq("Hồ sơ ứng tuyển chưa phù hợp"), contentCaptor.capture(),
                eq(TrangThaiThongBao.SENT), any(), any());
        assertThat(contentCaptor.getValue())
                .contains("vị trí Backend Developer", "Công ty ABC", "chưa phù hợp")
                .doesNotContain("Ghi chú từ nhà tuyển dụng");
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().title()).isEqualTo("Hồ sơ ứng tuyển chưa phù hợp");
        assertThat(eventCaptor.getValue().content()).isEqualTo(contentCaptor.getValue());
    }

    @Test
    void queuesEmailEventWhenStatusChangeWithRecipient() {
        givenTargetAndCandidate();

        service.thongBaoDoiTrangThai(11L, TrangThaiUngTuyen.VIEWED, null);

        ArgumentCaptor<ThongBaoEmailEvent> eventCaptor = ArgumentCaptor.forClass(ThongBaoEmailEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().notifId()).isNotNull();
        assertThat(eventCaptor.getValue().email()).isEqualTo("candidate@example.com");
        assertThat(eventCaptor.getValue().title()).isEqualTo("Hồ sơ ứng tuyển đã được xem");
        verify(thongBaoRepository).insert(eq(7L), eq(11L), eq(KenhThongBao.EMAIL),
                eq("Hồ sơ ứng tuyển đã được xem"), eq("Công ty ABC đã xem hồ sơ ứng tuyển " +
                        "vị trí Backend Developer của bạn."),
                eq(TrangThaiThongBao.QUEUED), isNull(), any());
    }

    @Test
    void skipsStatusesThatAreNotEmployerActions() {
        service.thongBaoDoiTrangThai(11L, TrangThaiUngTuyen.WITHDRAWN, null);
        service.thongBaoDoiTrangThai(11L, TrangThaiUngTuyen.SUBMITTED, null);

        verifyNoInteractions(hoSoUngTuyenRepository, thongBaoRepository, taiKhoanRepository,
                eventPublisher);
    }

    @Test
    void skipsEmailWhenCandidateHasNoAccountEmail() {
        when(hoSoUngTuyenRepository.findNotificationTarget(11L))
                .thenReturn(Optional.of(new NotificationTarget(7L, "Backend Developer", "Công ty ABC")));
        when(taiKhoanRepository.findById(7L)).thenReturn(Optional.empty());

        service.thongBaoDoiTrangThai(11L, TrangThaiUngTuyen.VIEWED, null);

        verify(thongBaoRepository).insert(eq(7L), eq(11L), eq(KenhThongBao.IN_APP),
                any(), any(), eq(TrangThaiThongBao.SENT), any(), any());
        verify(thongBaoRepository, never()).insert(any(), any(), eq(KenhThongBao.EMAIL),
                any(), any(), any(), any(), any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void skipsEverythingWhenApplicationHasNoRecipient() {
        when(hoSoUngTuyenRepository.findNotificationTarget(11L)).thenReturn(Optional.empty());

        service.thongBaoDoiTrangThai(11L, TrangThaiUngTuyen.HIRED, null);

        verifyNoInteractions(thongBaoRepository, taiKhoanRepository, eventPublisher);
    }

    @Test
    void notifiesEmployerInAppAndEmailWhenCandidateWithdraws() {
        when(hoSoUngTuyenRepository.findEmployerNotificationTarget(11L))
                .thenReturn(Optional.of(new EmployerNotificationTarget(9L, "Backend Developer", "Nguyễn Văn A")));
        TaiKhoan employer = new TaiKhoan();
        employer.setAccountId(9L);
        employer.setEmail("employer@example.com");
        when(taiKhoanRepository.findById(9L)).thenReturn(Optional.of(employer));

        service.thongBaoUngVienRutHoSo(11L);

        verify(thongBaoRepository).insert(eq(9L), eq(11L), eq(KenhThongBao.IN_APP),
                eq("Ứng viên đã rút hồ sơ"),
                eq("Nguyễn Văn A đã rút hồ sơ ứng tuyển vào vị trí Backend Developer."),
                eq(TrangThaiThongBao.SENT), any(), any());
        verify(thongBaoRepository).insert(eq(9L), eq(11L), eq(KenhThongBao.EMAIL),
                eq("Ứng viên đã rút hồ sơ"),
                eq("Nguyễn Văn A đã rút hồ sơ ứng tuyển vào vị trí Backend Developer."),
                eq(TrangThaiThongBao.QUEUED), isNull(), any());
        verify(eventPublisher).publishEvent(any(ThongBaoEmailEvent.class));
    }

    @Test
    void listsInAppNotificationsWithUnreadFlagAndUnreadCount() {
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-12-07T09:00:00Z");
        OffsetDateTime readAt = OffsetDateTime.parse("2026-12-07T10:00:00Z");
        when(thongBaoRepository.countInApp(7L, false)).thenReturn(2L);
        when(thongBaoRepository.findInApp(7L, false, 20, 0L)).thenReturn(List.of(
                new ThongBaoRow(1L, 11L, 100L, "Mời phỏng vấn",
                        "Công ty ABC mời bạn phỏng vấn.", createdAt, null),
                new ThongBaoRow(2L, null, null, "Hồ sơ ứng tuyển đã được xem",
                        "Nhà tuyển dụng đã xem hồ sơ.", createdAt.minusHours(1), readAt)));
        when(thongBaoRepository.countUnread(7L)).thenReturn(1L);

        ThongBaoPageResponse response = service.list(7L, false, 0, 20);

        assertThat(response.items()).hasSize(2);
        assertThat(response.items().get(0).notifId()).isEqualTo(1L);
        assertThat(response.items().get(0).jobId()).isEqualTo(100L);
        assertThat(response.items().get(0).unread()).isTrue();
        assertThat(response.items().get(0).readAt()).isNull();
        assertThat(response.items().get(1).unread()).isFalse();
        assertThat(response.items().get(1).readAt()).isEqualTo(readAt);
        assertThat(response.unreadCount()).isEqualTo(1L);
        assertThat(response.totalItems()).isEqualTo(2L);
        assertThat(response.totalPages()).isEqualTo(1);
    }

    @Test
    void passesUnreadFilterToRepository() {
        when(thongBaoRepository.countInApp(7L, true)).thenReturn(0L);
        when(thongBaoRepository.countUnread(7L)).thenReturn(0L);

        ThongBaoPageResponse response = service.list(7L, true, 0, 20);

        assertThat(response.items()).isEmpty();
        verify(thongBaoRepository, never()).findInApp(anyLong(), anyBoolean(), anyInt(), anyLong());
    }

    @Test
    void clampsPagingParameters() {
        when(thongBaoRepository.countInApp(7L, false)).thenReturn(0L);
        when(thongBaoRepository.countUnread(7L)).thenReturn(0L);

        ThongBaoPageResponse response = service.list(7L, false, -3, 999);

        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(100);
        assertThat(response.totalPages()).isZero();
    }

    @Test
    void usesDefaultPageSizeWhenSizeIsNotPositive() {
        when(thongBaoRepository.countInApp(7L, false)).thenReturn(0L);
        when(thongBaoRepository.countUnread(7L)).thenReturn(0L);

        assertThat(service.list(7L, false, 0, 0).size()).isEqualTo(20);
    }

    @Test
    void marksNotificationRead() {
        OffsetDateTime readAt = OffsetDateTime.parse("2026-12-07T10:00:00Z");
        when(thongBaoRepository.markRead(eq(5L), eq(7L), any()))
                .thenReturn(Optional.of(new ThongBaoReadRow(5L, readAt)));

        ThongBaoReadResponse response = service.markRead(7L, 5L);

        assertThat(response.notifId()).isEqualTo(5L);
        assertThat(response.readAt()).isEqualTo(readAt);
    }

    @Test
    void returns404WhenNotificationIsNotOfAccount() {
        when(thongBaoRepository.markRead(eq(5L), eq(7L), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead(7L, 5L))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> {
                    AuthException authException = (AuthException) exception;
                    assertThat(authException.getCode()).isEqualTo("NOTIF_NOT_FOUND");
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(authException.getMessage()).isEqualTo("Không tìm thấy thông báo.");
                });
    }

    private void givenTargetAndCandidate() {
        when(hoSoUngTuyenRepository.findNotificationTarget(11L))
                .thenReturn(Optional.of(new NotificationTarget(7L, "Backend Developer", "Công ty ABC")));
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(7L);
        account.setEmail("candidate@example.com");
        when(taiKhoanRepository.findById(7L)).thenReturn(Optional.of(account));
    }
}
