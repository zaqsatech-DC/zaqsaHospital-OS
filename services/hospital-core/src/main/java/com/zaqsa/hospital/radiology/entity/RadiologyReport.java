package com.zaqsa.hospital.radiology.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "radiology_reports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RadiologyReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "findings", columnDefinition = "LONGTEXT")
    private String findings;

    @Column(name = "impression", columnDefinition = "TEXT")
    private String impression;

    @Column(name = "recommendations", columnDefinition = "TEXT")
    private String recommendations;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "image_urls", columnDefinition = "JSON")
    private List<String> imageUrls;

    @Column(name = "dicom_study_uid", length = 255)
    private String dicomStudyUid;

    @Column(name = "version", nullable = false, columnDefinition = "TINYINT UNSIGNED")
    @Builder.Default
    private Integer version = 1;

    @Column(name = "is_current", nullable = false, columnDefinition = "TINYINT(1)")
    @Builder.Default
    private Boolean isCurrent = Boolean.TRUE;

    @Column(name = "reported_by")
    private Long reportedBy;

    @Column(name = "reported_at")
    private LocalDateTime reportedAt;

    @Column(name = "signed_by")
    private Long signedBy;

    @Column(name = "signed_at")
    private LocalDateTime signedAt;

    @Column(name = "report_url", length = 500)
    private String reportUrl;

    @PrePersist
    protected void onCreate() {
        if (version == null) {
            version = 1;
        }
        if (isCurrent == null) {
            isCurrent = Boolean.TRUE;
        }
        if (reportedAt == null) {
            reportedAt = LocalDateTime.now();
        }
    }
}
