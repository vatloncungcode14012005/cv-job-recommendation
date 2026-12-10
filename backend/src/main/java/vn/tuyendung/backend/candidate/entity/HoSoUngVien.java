package vn.tuyendung.backend.candidate.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.common.entity.LongNumericConverter;
import vn.tuyendung.backend.auth.entity.TaiKhoan;

@Entity
@Table(name = "ho_so_ung_vien")
public class HoSoUngVien {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "profile_id")
    private Long profileId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private TaiKhoan taiKhoan;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "location", length = 150)
    private String location;

    @Column(name = "desired_position", length = 150)
    private String desiredPosition;

    @Convert(converter = LongNumericConverter.class)
    @Column(name = "desired_salary_min")
    private Long desiredSalaryMin;

    @Convert(converter = LongNumericConverter.class)
    @Column(name = "desired_salary_max")
    private Long desiredSalaryMax;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "work_type", columnDefinition = "hinh_thuc_lam_viec")
    private HinhThucLamViec workType;

    @Column(name = "visibility_flag", nullable = false)
    private Boolean visibilityFlag = true;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "profile_status", nullable = false, columnDefinition = "trang_thai_ho_so")
    private TrangThaiHoSo profileStatus = TrangThaiHoSo.NO_CV;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;

    public Long getProfileId() {
        return profileId;
    }
    public void setProfileId(Long profileId) {
        this.profileId = profileId;
    }
    public TaiKhoan getTaiKhoan() {
        return taiKhoan;
    }
    public void setTaiKhoan(TaiKhoan taiKhoan) {
        this.taiKhoan = taiKhoan;
    }
    public Long getAccountId() {
        return taiKhoan != null ? taiKhoan.getAccountId() : null;
    }
    public String getFullName() {
        return fullName;
    }
    public void setFullName(String fullName) {
        this.fullName = fullName;
    }
    public String getPhone() {
        return phone;
    }
    public void setPhone(String phone) {
        this.phone = phone;
    }
    public String getLocation() {
        return location;
    }
    public void setLocation(String location) {
        this.location = location;
    }
    public String getDesiredPosition() {
        return desiredPosition;
    }
    public void setDesiredPosition(String desiredPosition) {
        this.desiredPosition = desiredPosition;
    }
    public Long getDesiredSalaryMin() {
        return desiredSalaryMin;
    }
    public void setDesiredSalaryMin(Long desiredSalaryMin) {
        this.desiredSalaryMin = desiredSalaryMin;
    }
    public Long getDesiredSalaryMax() {
        return desiredSalaryMax;
    }
    public void setDesiredSalaryMax(Long desiredSalaryMax) {
        this.desiredSalaryMax = desiredSalaryMax;
    }
    public HinhThucLamViec getWorkType() {
        return workType;
    }
    public void setWorkType(HinhThucLamViec workType) {
        this.workType = workType;
    }
    public Boolean getVisibilityFlag() {
        return visibilityFlag;
    }
    public void setVisibilityFlag(Boolean visibilityFlag) {
        this.visibilityFlag = visibilityFlag;
    }
    public TrangThaiHoSo getProfileStatus() {
        return profileStatus;
    }
    public void setProfileStatus(TrangThaiHoSo profileStatus) {
        this.profileStatus = profileStatus;
    }
    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
    public OffsetDateTime getDeletedAt() {
        return deletedAt;
    }
    public void setDeletedAt(OffsetDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }
}
