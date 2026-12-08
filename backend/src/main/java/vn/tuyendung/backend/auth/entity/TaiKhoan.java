package vn.tuyendung.backend.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;

@Entity
@Table(name = "tai_khoan")
public class TaiKhoan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "account_id")
    private Long accountId;

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "role", nullable = false, columnDefinition = "vai_tro_tai_khoan")
    private VaiTroTaiKhoan role;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "trang_thai_tai_khoan")
    private TrangThaiTaiKhoan status = TrangThaiTaiKhoan.UNVERIFIED;

    @Column(name = "verify_token", length = 64)
    private String verifyToken;

    @Column(name = "verify_expires_at")
    private OffsetDateTime verifyExpiresAt;

    @Column(name = "reset_token", length = 64)
    private String resetToken;

    @Column(name = "reset_expires_at")
    private OffsetDateTime resetExpiresAt;

    @Column(name = "last_login_at")
    private OffsetDateTime lastLoginAt;

    @Column(name = "consent_at")
    private OffsetDateTime consentAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public VaiTroTaiKhoan getRole() {
        return role;
    }

    public void setRole(VaiTroTaiKhoan role) {
        this.role = role;
    }

    public TrangThaiTaiKhoan getStatus() {
        return status;
    }

    public void setStatus(TrangThaiTaiKhoan status) {
        this.status = status;
    }

    public String getVerifyToken() {
        return verifyToken;
    }

    public void setVerifyToken(String verifyToken) {
        this.verifyToken = verifyToken;
    }

    public OffsetDateTime getVerifyExpiresAt() {
        return verifyExpiresAt;
    }

    public void setVerifyExpiresAt(OffsetDateTime verifyExpiresAt) {
        this.verifyExpiresAt = verifyExpiresAt;
    }

    public String getResetToken() {
        return resetToken;
    }

    public void setResetToken(String resetToken) {
        this.resetToken = resetToken;
    }

    public OffsetDateTime getResetExpiresAt() {
        return resetExpiresAt;
    }

    public void setResetExpiresAt(OffsetDateTime resetExpiresAt) {
        this.resetExpiresAt = resetExpiresAt;
    }

    public OffsetDateTime getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(OffsetDateTime lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    public OffsetDateTime getConsentAt() {
        return consentAt;
    }

    public void setConsentAt(OffsetDateTime consentAt) {
        this.consentAt = consentAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
