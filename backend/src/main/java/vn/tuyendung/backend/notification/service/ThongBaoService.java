package vn.tuyendung.backend.notification.service;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vn.tuyendung.backend.notification.dto.ThongBaoItemResponse;
import vn.tuyendung.backend.notification.dto.ThongBaoPageResponse;
import vn.tuyendung.backend.notification.dto.ThongBaoReadResponse;
import vn.tuyendung.backend.notification.entity.KenhThongBao;
import vn.tuyendung.backend.notification.entity.TrangThaiThongBao;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import static vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.EmployerNotificationTarget;
import static vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.NotificationTarget;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.notification.repository.ThongBaoRepository;
import vn.tuyendung.backend.notification.repository.ThongBaoRepository.ThongBaoReadRow;
import vn.tuyendung.backend.notification.repository.ThongBaoRepository.ThongBaoRow;

/**
 * M31 / QT-10 bước 4 — thông báo cho ứng viên khi nhà tuyển dụng đổi trạng thái hồ sơ (FR-26);
 * M36 / M-06 — đọc thông báo trong hệ thống, lọc chưa đọc và đánh dấu đã đọc (QT-13, UC-14).
 * Mỗi lần đổi trạng thái ghi hai dòng vào {@code thong_bao}: kênh {@code IN_APP} (luôn gửi được
 * nên {@code SENT}) và kênh {@code EMAIL} ở trạng thái {@code QUEUED}. M37: email được gửi sau
 * khi transaction commit bởi {@link ThongBaoEmailListener} trên executor {@code mailExecutor},
 * rồi dòng email chuyển {@code SENT}/{@code FAILED} — SMTP chậm/lỗi không làm hỏng việc đổi
 * trạng thái.
 *
 * Phương thức không mở transaction riêng: chạy trong transaction của lệnh đổi trạng thái (M30)
 * để thông báo và trạng thái mới cùng commit.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ThongBaoService {

    private static final int TIEU_DE_TOI_DA = 200;
    private static final int SIZE_MAC_DINH = 20;
    private static final int SIZE_TOI_DA = 100;

    private final HoSoUngTuyenRepository hoSoUngTuyenRepository;
    private final ThongBaoRepository thongBaoRepository;
    private final TaiKhoanRepository taiKhoanRepository;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * M36 / M-06 — danh sách thông báo kênh trong hệ thống của tài khoản, mới nhất trước, kèm số
     * chưa đọc cho biểu tượng chuông. `unreadOnly = true` là bộ lọc "Chưa đọc" của M-06.
     */
    public ThongBaoPageResponse list(Long accountId, boolean unreadOnly, int page, int size) {
        int soTrang = Math.max(page, 0);
        int kichThuoc = size <= 0 ? SIZE_MAC_DINH : Math.min(size, SIZE_TOI_DA);
        long offset = (long) soTrang * kichThuoc;

        long total = thongBaoRepository.countInApp(accountId, unreadOnly);
        List<ThongBaoItemResponse> items = total == 0
                ? List.of()
                : thongBaoRepository.findInApp(accountId, unreadOnly, kichThuoc, offset).stream()
                        .map(row -> new ThongBaoItemResponse(
                                row.notifId(),
                                row.applicationId(),
                                row.jobId(),
                                row.title(),
                                row.content(),
                                row.createdAt(),
                                row.readAt(),
                                row.readAt() == null))
                        .toList();

        int totalPages = (int) ((total + kichThuoc - 1) / kichThuoc);
        return new ThongBaoPageResponse(
                items, soTrang, kichThuoc, total, totalPages,
                thongBaoRepository.countUnread(accountId));
    }

    /**
     * M36 — đánh dấu một thông báo trong hệ thống là đã đọc (idempotent). Thông báo không tồn tại
     * hoặc của tài khoản khác trả 404 `NOTIF_NOT_FOUND` để không lộ dữ liệu của người khác.
     */
    public ThongBaoReadResponse markRead(Long accountId, Long notifId) {
        ThongBaoReadRow row = thongBaoRepository.markRead(notifId, accountId, OffsetDateTime.now())
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "NOTIF_NOT_FOUND",
                        "Không tìm thấy thông báo."));
        return new ThongBaoReadResponse(row.notifId(), row.readAt());
    }

    /**
     * Ghi thông báo trong hệ thống và gửi email cho ứng viên. Trạng thái không có mẫu thông báo
     * (vd. {@code SUBMITTED}, {@code WITHDRAWN}) được bỏ qua vì đó không phải bước xử lý của
     * nhà tuyển dụng.
     */
    public void thongBaoDoiTrangThai(Long applicationId, TrangThaiUngTuyen status, String note) {
        if (!coMauThongBao(status)) {
            return;
        }
        NotificationTarget target = hoSoUngTuyenRepository.findNotificationTarget(applicationId)
                .orElse(null);
        if (target == null) {
            log.warn("Không tìm thấy người nhận thông báo cho application_id={}", applicationId);
            return;
        }

        String title = gioiHanTieuDe(tieuDe(status));
        String content = noiDung(status, target, note);

        OffsetDateTime now = OffsetDateTime.now();
        thongBaoRepository.insert(target.accountId(), applicationId, KenhThongBao.IN_APP,
                title, content, TrangThaiThongBao.SENT, now, now);

        String email = taiKhoanRepository.findById(target.accountId())
                .map(account -> account.getEmail())
                .orElse(null);
        if (email == null || email.isBlank()) {
            log.warn("Tài khoản account_id={} không có email nhận thông báo", target.accountId());
            return;
        }
        Long notifId = thongBaoRepository.insert(target.accountId(), applicationId,
                KenhThongBao.EMAIL, title, content, TrangThaiThongBao.QUEUED, null, now);
        eventPublisher.publishEvent(new ThongBaoEmailEvent(notifId, email, title, content));
    }

    /**
     * Gửi thông báo trong hệ thống + email cho Nhà tuyển dụng khi ứng viên rút hồ sơ (Bảng 5.22).
     */
    public void thongBaoUngVienRutHoSo(Long applicationId) {
        EmployerNotificationTarget target = hoSoUngTuyenRepository
                .findEmployerNotificationTarget(applicationId)
                .orElse(null);
        if (target == null) {
            log.warn("Không tìm thấy nhà tuyển dụng nhận thông báo rút hồ sơ cho application_id={}", applicationId);
            return;
        }

        String title = "Ứng viên đã rút hồ sơ";
        String candidate = target.candidateName() == null || target.candidateName().isBlank()
                ? "Một ứng viên"
                : target.candidateName();
        String jobTitle = target.jobTitle() == null || target.jobTitle().isBlank()
                ? "tin tuyển dụng"
                : target.jobTitle();
        String content = candidate + " đã rút hồ sơ ứng tuyển vào vị trí " + jobTitle + ".";

        OffsetDateTime now = OffsetDateTime.now();
        thongBaoRepository.insert(target.accountId(), applicationId, KenhThongBao.IN_APP,
                title, content, TrangThaiThongBao.SENT, now, now);

        String email = taiKhoanRepository.findById(target.accountId())
                .map(account -> account.getEmail())
                .orElse(null);
        if (email == null || email.isBlank()) {
            log.warn("Tài khoản nhà tuyển dụng account_id={} không có email nhận thông báo", target.accountId());
            return;
        }
        Long notifId = thongBaoRepository.insert(target.accountId(), applicationId,
                KenhThongBao.EMAIL, title, content, TrangThaiThongBao.QUEUED, null, now);
        eventPublisher.publishEvent(new ThongBaoEmailEvent(notifId, email, title, content));
    }

    private static boolean coMauThongBao(TrangThaiUngTuyen status) {
        return status == TrangThaiUngTuyen.VIEWED
                || status == TrangThaiUngTuyen.INTERVIEW
                || status == TrangThaiUngTuyen.REJECTED
                || status == TrangThaiUngTuyen.HIRED;
    }

    private static String tieuDe(TrangThaiUngTuyen status) {
        return switch (status) {
            case VIEWED -> "Hồ sơ ứng tuyển đã được xem";
            case INTERVIEW -> "Mời phỏng vấn";
            case REJECTED -> "Hồ sơ ứng tuyển chưa phù hợp";
            case HIRED -> "Chúc mừng! Bạn đã được nhận";
            default -> "";
        };
    }

    /** Nội dung nêu rõ công ty + vị trí; ghi chú của nhà tuyển dụng (nếu có) nối ở cuối. */
    private static String noiDung(TrangThaiUngTuyen status, NotificationTarget target, String note) {
        String viTri = target.jobTitle() == null || target.jobTitle().isBlank()
                ? "đã ứng tuyển"
                : "vị trí " + target.jobTitle();
        String congTy = target.companyName() == null || target.companyName().isBlank()
                ? "Nhà tuyển dụng"
                : target.companyName();
        String content = switch (status) {
            case VIEWED -> congTy + " đã xem hồ sơ ứng tuyển " + viTri + " của bạn.";
            case INTERVIEW -> congTy + " mời bạn tham gia phỏng vấn cho " + viTri + ".";
            case REJECTED -> "Hồ sơ ứng tuyển " + viTri + " tại " + congTy
                    + " chưa phù hợp lần này.";
            case HIRED -> congTy + " đã nhận bạn vào " + viTri + ".";
            default -> "";
        };
        if (note == null || note.isBlank()) {
            return content;
        }
        return content + "\nGhi chú từ nhà tuyển dụng: " + note;
    }

    private static String gioiHanTieuDe(String title) {
        return title.length() <= TIEU_DE_TOI_DA ? title : title.substring(0, TIEU_DE_TOI_DA);
    }
}
