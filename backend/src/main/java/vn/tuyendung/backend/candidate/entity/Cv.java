package vn.tuyendung.backend.candidate.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;

@Entity
@Table(name = "cv")
public class Cv {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cv_id")
    private Long cvId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_id", nullable = false)
    private HoSoUngVien hoSo;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "file_path", nullable = false, length = 500)
    private String filePath;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "file_type", nullable = false, columnDefinition = "loai_tep_cv")
    private LoaiTepCv fileType;

    @Column(name = "file_size_kb", nullable = false)
    private Integer fileSizeKb;

    @Column(name = "uploaded_at", nullable = false)
    private OffsetDateTime uploadedAt;

    @Column(name = "is_primary", nullable = false)
    private Boolean isPrimary = Boolean.FALSE;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "extraction_status", nullable = false, columnDefinition = "trang_thai_trich_xuat")
    private TrangThaiTrichXuat extractionStatus = TrangThaiTrichXuat.PENDING;

    @Column(name = "extracted_text")
    private String extractedText;

    @Column(name = "checksum", length = 64)
    private String checksum;

    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;

    @Column(name = "file_purged_at")
    private OffsetDateTime filePurgedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public Long getCvId() {
        return cvId;
    }
    public void setCvId(Long cvId) {
        this.cvId = cvId;
    }
    public HoSoUngVien getHoSo() {
        return hoSo;
    }
    public void setHoSo(HoSoUngVien hoSo) {
        this.hoSo = hoSo;
    }
    public Long getProfileId() {
        return hoSo != null ? hoSo.getProfileId() : null;
    }
    public String getFileName() {
        return fileName;
    }
    public void setFileName(String fileName) {
        this.fileName = fileName;
    }
    public String getFilePath() {
        return filePath;
    }
    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }
    public LoaiTepCv getFileType() {
        return fileType;
    }
    public void setFileType(LoaiTepCv fileType) {
        this.fileType = fileType;
    }
    public Integer getFileSizeKb() {
        return fileSizeKb;
    }
    public void setFileSizeKb(Integer fileSizeKb) {
        this.fileSizeKb = fileSizeKb;
    }
    public OffsetDateTime getUploadedAt() {
        return uploadedAt;
    }
    public void setUploadedAt(OffsetDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }
    public Boolean getIsPrimary() {
        return isPrimary;
    }
    public void setIsPrimary(Boolean isPrimary) {
        this.isPrimary = isPrimary;
    }
    public TrangThaiTrichXuat getExtractionStatus() {
        return extractionStatus;
    }
    public void setExtractionStatus(TrangThaiTrichXuat extractionStatus) {
        this.extractionStatus = extractionStatus;
    }
    public String getExtractedText() {
        return extractedText;
    }
    public void setExtractedText(String extractedText) {
        this.extractedText = extractedText;
    }
    public String getChecksum() {
        return checksum;
    }
    public void setChecksum(String checksum) {
        this.checksum = checksum;
    }
    public OffsetDateTime getDeletedAt() {
        return deletedAt;
    }
    public void setDeletedAt(OffsetDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }
    public OffsetDateTime getFilePurgedAt() {
        return filePurgedAt;
    }
    public void setFilePurgedAt(OffsetDateTime filePurgedAt) {
        this.filePurgedAt = filePurgedAt;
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
}
