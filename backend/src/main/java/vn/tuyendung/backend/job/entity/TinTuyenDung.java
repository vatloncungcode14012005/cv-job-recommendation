package vn.tuyendung.backend.job.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;

/**
 * Tin tuyển dụng (bảng {@code tin_tuyen_dung}, nhóm 2). M22 chỉ tạo/sửa/xoá tin ở trạng thái
 * {@code DRAFT} và gắn kỹ năng từ danh mục; gửi duyệt (PENDING) thuộc M23, duyệt/từ chối thuộc M25–M27.
 */
@Entity
@Table(name = "tin_tuyen_dung")
@Getter
@Setter
@NoArgsConstructor
public class TinTuyenDung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "required_skills")
    private String requiredSkills;

    @Column(name = "min_experience")
    private BigDecimal minExperience;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "job_level", columnDefinition = "cap_bac_tin")
    private CapBacTin jobLevel;

    @Column(name = "location", nullable = false, length = 150)
    private String location;

    @Column(name = "salary_min")
    private BigDecimal salaryMin;

    @Column(name = "salary_max")
    private BigDecimal salaryMax;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "work_type", nullable = false, columnDefinition = "hinh_thuc_lam_viec")
    private HinhThucLamViec workType;

    @Column(name = "deadline")
    private LocalDate deadline;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "trang_thai_tin")
    private TrangThaiTin status = TrangThaiTin.DRAFT;

    @Column(name = "reject_reason")
    private String rejectReason;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "industry_id", nullable = false)
    private Long industryId;

    @Column(name = "view_count", nullable = false)
    private Integer viewCount = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
