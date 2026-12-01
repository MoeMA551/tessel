package com.moema.tessel.attendance;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * A difference between the rota and the punches (late, left early, missed).
 * Life cycle: OPEN -> employee explains -> JUSTIFIED -> manager -> ACCEPTED or REJECTED.
 */
@Entity
@Table(name = "gaps")
public class Gap {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "shift_id", nullable = false)
    private Long shiftId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GapType type;

    @Column(nullable = false)
    private int minutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GapStatus status;

    private String reason;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "file_type")
    private String fileType;

    @Column(name = "justified_at")
    private Instant justifiedAt;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "review_reason")
    private String reviewReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private Integer version;

    protected Gap() {
        // for JPA
    }

    public Gap(Long userId, Long shiftId, GapType type, int minutes, Instant createdAt) {
        this.userId = userId;
        this.shiftId = shiftId;
        this.type = type;
        this.minutes = minutes;
        this.createdAt = createdAt;
        this.status = GapStatus.OPEN;
    }

    public void justify(String reason, Instant when) {
        if (status != GapStatus.OPEN) {
            throw new IllegalStateException("Only open gaps can be explained");
        }
        this.reason = reason;
        this.justifiedAt = when;
        this.status = GapStatus.JUSTIFIED;
    }

    public void attachFile(String name, String contentType) {
        this.fileName = name;
        this.fileType = contentType;
    }

    public void review(boolean accept, Long managerId, String reviewReason, Instant when) {
        if (status != GapStatus.JUSTIFIED) {
            throw new IllegalStateException("Only explained gaps can be reviewed");
        }
        this.status = accept ? GapStatus.ACCEPTED : GapStatus.REJECTED;
        this.reviewedBy = managerId;
        this.reviewReason = reviewReason;
        this.reviewedAt = when;
    }

    public boolean hasFile() {
        return fileName != null;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getShiftId() {
        return shiftId;
    }

    public GapType getType() {
        return type;
    }

    public int getMinutes() {
        return minutes;
    }

    public GapStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public String getFileName() {
        return fileName;
    }

    public String getFileType() {
        return fileType;
    }

    public Instant getJustifiedAt() {
        return justifiedAt;
    }

    public Long getReviewedBy() {
        return reviewedBy;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public String getReviewReason() {
        return reviewReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
