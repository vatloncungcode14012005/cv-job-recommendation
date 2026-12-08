package vn.tuyendung.backend.auth.entity;

import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Kỹ năng yêu cầu của tin (bảng nối {@code tin_ky_nang}, khóa chính ghép {@code job_id + category_id}).
 * {@code categoryId} trỏ tới {@code danh_muc.category_id} với {@code type = 'SKILL'}.
 */
@Entity
@Table(name = "tin_ky_nang")
@IdClass(TinKyNang.TinKyNangId.class)
@Getter
@Setter
@NoArgsConstructor
public class TinKyNang {

    @Id
    @Column(name = "job_id")
    private Long jobId;

    @Id
    @Column(name = "category_id")
    private Long categoryId;

    /** Cột {@code weight} là SMALLINT (V1), nên phải khai báo JDBC type tương ứng để Hibernate
     * bind đúng và {@code ddl-auto=validate} không báo lệch kiểu. */
    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "weight")
    private Integer weight;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public TinKyNang(Long jobId, Long categoryId, Integer weight) {
        this.jobId = jobId;
        this.categoryId = categoryId;
        this.weight = weight;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class TinKyNangId implements Serializable {

        private Long jobId;
        private Long categoryId;

        public TinKyNangId(Long jobId, Long categoryId) {
            this.jobId = jobId;
            this.categoryId = categoryId;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof TinKyNangId that)) {
                return false;
            }
            return Objects.equals(jobId, that.jobId) && Objects.equals(categoryId, that.categoryId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(jobId, categoryId);
        }
    }
}
