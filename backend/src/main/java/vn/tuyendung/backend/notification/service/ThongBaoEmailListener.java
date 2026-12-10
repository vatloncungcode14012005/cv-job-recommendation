package vn.tuyendung.backend.notification.service;

import java.time.OffsetDateTime;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.notification.repository.ThongBaoRepository;
import vn.tuyendung.backend.common.service.MailService;

/**
 * M37 / FR-26, NFR-09 — gửi email thông báo sau khi transaction đổi trạng thái đã commit, trên
 * executor {@code mailExecutor} để không giữ transaction/làm chậm request. Kết quả gửi được ghi
 * lại vào chính dòng {@code thong_bao} kênh `EMAIL`: `SENT` + `sent_at` hoặc `FAILED`.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class ThongBaoEmailListener {

    private final MailService mailService;
    private final ThongBaoRepository thongBaoRepository;

    @Async("mailExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEmailQueued(ThongBaoEmailEvent event) {
        if (event == null) {
            return;
        }
        try {
            mailService.sendApplicationStatusEmail(
                    event.email(), event.title(), event.content());
            thongBaoRepository.markSent(event.notifId(), OffsetDateTime.now());
            log.info("Đã gửi email thông báo notif_id={} tới {}", event.notifId(), event.email());
        } catch (RuntimeException exception) {
            log.warn("Gửi email thông báo notif_id={} tới {} thất bại: {}",
                    event.notifId(), event.email(), exception.toString());
            thongBaoRepository.markFailed(event.notifId(), OffsetDateTime.now());
        }
    }
}
