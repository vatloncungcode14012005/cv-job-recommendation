package vn.tuyendung.backend.common.service;

public interface MailService {

    void sendVerificationEmail(String to, String rawToken);

    void sendPasswordResetEmail(String to, String rawToken);

    /** M31/FR-26 — email thông báo khi nhà tuyển dụng đổi trạng thái hồ sơ ứng tuyển. */
    void sendApplicationStatusEmail(String to, String title, String content);
}
