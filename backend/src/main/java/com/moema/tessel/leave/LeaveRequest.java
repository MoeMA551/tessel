package com.moema.tessel.leave;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "leave_requests")
public class LeaveRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LeaveType type;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    private int days;

    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LeaveStatus status;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_reason")
    private String decisionReason;

    /** Optimistic locking: if two people decide at the same moment, the second one fails. */
    @Version
    private Integer version;

    protected LeaveRequest() {
        // for JPA
    }

    public LeaveRequest(Long userId, LeaveType type, LocalDate startDate, LocalDate endDate, int days, String note) {
        this.userId = userId;
        this.type = type;
        this.startDate = startDate;
        this.endDate = endDate;
        this.days = days;
        this.note = note;
        this.status = LeaveStatus.PENDING;
    }

    public void approve(Long managerId, String reason, Instant when) {
        decide(LeaveStatus.APPROVED, managerId, reason, when);
    }

    public void deny(Long managerId, String reason, Instant when) {
        decide(LeaveStatus.DENIED, managerId, reason, when);
    }

    private void decide(LeaveStatus newStatus, Long managerId, String reason, Instant when) {
        if (status != LeaveStatus.PENDING) {
            throw new IllegalStateException("Only pending requests can be decided");
        }
        this.status = newStatus;
        this.decidedBy = managerId;
        this.decisionReason = reason;
        this.decidedAt = when;
    }

    public boolean isPending() {
        return status == LeaveStatus.PENDING;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public LeaveType getType() {
        return type;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public int getDays() {
        return days;
    }

    public String getNote() {
        return note;
    }

    public LeaveStatus getStatus() {
        return status;
    }

    public Long getDecidedBy() {
        return decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public String getDecisionReason() {
        return decisionReason;
    }
}
